# Plano 04: Status do agendamento

Spec: [`spec.md`](spec.md). Depende de: constituição (§3, §5, §6, §8), plano 00 (V1: `ck_agendamento_status`, `ck_agendamento_motivo`, coluna `versao`, D6/R2), plano 01 (D2 códigos HTTP, D3/D4 tratador de erros), plano 03 (entidade `Agendamento`, `AgendamentoResponse`, D1 ordem das validações).

O que o PDF diz e a spec segue:
- rota `/agendamentos/{id}/status`, "muda o status"; o método HTTP fica a critério do candidato;
- AGENDADO → CONFIRMADO ou CANCELADO; CONFIRMADO → REALIZADO ou CANCELADO; REALIZADO e CANCELADO são finais;
- qualquer outra transição é recusada com mensagem clara; o cancelamento exige motivo;
- cenários 9 (confirmar o 1), 10 (o 4, cancelado, para CONFIRMADO: "CANCELADO é um status final") e 11 (o 3 para CANCELADO sem motivo: "o cancelamento exige um motivo").

O PDF não fixa códigos HTTP, o nome do campo do motivo na requisição nem regras de concorrência.

## Rota

| Rota | Método | Sucesso |
|---|---|---|
| `/agendamentos/{id}/status` | `PATCH` | `200 OK`, corpo `AgendamentoResponse` (o mesmo da spec 03) |

Corpo: `{"status": "CANCELADO", "motivoCancelamento": "Paciente desistiu"}`.

## Componentes

| Componente | Camada | Critérios |
|---|---|---|
| `StatusAgendamento` (transições permitidas de cada status) | Domínio | ST-07, ST-10 |
| `Agendamento.mudarStatus(novo, motivo)` | Domínio | ST-01 a ST-10, ST-14 |
| `@Version versao` em `Agendamento` + handler `409` de trava otimista | Domínio / Comum | MD-06 |
| `MudarStatusRequest`, `AgendamentoService.mudarStatus` | DTO / Service | ST-11, ST-13, ST-14 |
| `AgendamentoController` (`PATCH`) + valores aceitos do enum no `TratadorDeErros` | Controller / Comum | ST-12 |

## Decisões

**D1. Método `PATCH`.** Muda uma parte do agendamento (o status), não o recurso inteiro.
- Alternativas: `PUT` (substituiria o recurso inteiro) e `POST` (criaria algo). Descartadas pela semântica.

**D2. Regras na entidade, ordem do ST-14.** `Agendamento.mudarStatus(novo, motivo)` confere, nesta ordem:
1. status atual final (REALIZADO ou CANCELADO): "X é um status final e não pode ser alterado";
2. transição fora da tabela, inclusive para o mesmo status (ST-10): "Transição de X para Y não permitida. Permitidas: A, B";
3. CANCELADO sem motivo útil: "O cancelamento exige um motivo";
4. motivo preenchido em outra transição: "O motivo só pode ser informado no cancelamento".
- As transições permitidas ficam no enum (`StatusAgendamento.permitidos()`), numa tabela só, que gera a mensagem do ST-07.
- Alternativa: regras no service. Descartada: são regras puras (constituição §5) e ficam testáveis com JUnit puro.
- Todas são **regra de negócio (422)**; dados inválidos e não encontrado vêm antes, pelo `@Valid` e pelo service (D1 do plano 03).

**D3. Motivo.**
- "Sem motivo útil" (ST-08) = ausente, vazio ou só espaços, igual ao `btrim(...) <> ''` do `ck_agendamento_motivo`.
- "Preenchido" (ST-09) = tem algum caractere que não é espaço. `""` ou `"  "` numa transição que não é cancelamento é tratado como ausente e aceito, e grava `null` (o `ck_agendamento_motivo` exige `NULL` fora do cancelamento).
- O motivo é gravado sem os espaços das pontas (`strip`).
- Limite de 500 caracteres (coluna da V1): `@Size(max = 500)` no DTO, 400 com o campo. O limite vale para o texto enviado, antes de tirar os espaços das pontas: um motivo de 500 caracteres úteis cercado de espaços é recusado. Caso de borda aceito.

**D4. Mudanças simultâneas (MD-06): `@Version` na coluna `versao`.**
- O Hibernate grava com `UPDATE ... WHERE id = ? AND versao = ?`. Se duas transações leem a mesma versão, a segunda grava zero linhas e o Spring lança `ObjectOptimisticLockingFailureException`.
- O `TratadorDeErros` traduz `OptimisticLockingFailureException` em 409 "O agendamento foi alterado por outra requisição ao mesmo tempo. Consulte e tente de novo.".
- A versão **não** vai na requisição nem na resposta: o PDF mostra `{ "status": ... }` e a resposta da spec 03. A trava cobre duas requisições simultâneas (a janela de leitura e gravação), não um cliente que leu o agendamento há minutos.
- Alternativa: `If-Match`/ETag com a versão. Descartada: muda o contrato do PDF e não é pedida. Fica em "o que faria com mais tempo".
- Alternativa: trava pessimista. Descartada no plano 00, D6.

**D5. ST-12: valores aceitos na mensagem.**
- Valor fora da lista (`"ADIADO"`): o `TratadorDeErros` reconhece o `InvalidFormatException` de um enum e responde 400 "Valor inválido para o campo status. Valores aceitos: AGENDADO, CONFIRMADO, REALIZADO, CANCELADO.". Genérico: vale para qualquer enum de qualquer DTO.
- Número no lugar do texto (`"status": 1`): por padrão o Jackson aceita e usa a posição do enum (1 = CONFIRMADO). Achado no teste da T4: `spring.jackson.deserialization.fail-on-numbers-for-enums: true` faz virar 400, com a mesma mensagem. Efeito global, como o `accept-float-as-int` do plano 01.
- Os dois 400 têm formatos diferentes, de propósito, como os outros erros de tipo do plano 01: ausente sai em `campos[]` (validação do `@Valid`); fora da lista sai só no `detail` (o JSON nem chega a virar DTO). Os dois dizem o campo e os valores aceitos.
- Ausente: `@NotNull(message = "é obrigatório. Valores aceitos: AGENDADO, CONFIRMADO, REALIZADO, CANCELADO")`.

**D6. Resposta.** O `AgendamentoResponse` da spec 03, como decide a spec: o `{id, status}` do cenário 9 é um subconjunto dele.

## Rastreabilidade

| Critério | Componente | Teste |
|---|---|---|
| ST-01 a ST-04 | `mudarStatus` | `AgendamentoTest` (transições válidas; motivo guardado), `AgendamentoServiceTest` (as quatro; ST-01 confere o status no momento da gravação), `AgendamentoControllerTest` (200, corpo) |
| ST-05, ST-06 | `mudarStatus` | `AgendamentoTest` (cada destino a partir de cada final) |
| ST-07, ST-10 | enum + `mudarStatus` | `AgendamentoTest` (toda transição fora da tabela, com a mensagem) |
| ST-08, ST-09 | `mudarStatus` | `AgendamentoTest` (null, vazio, espaços; motivo fora do cancelamento) |
| ST-11 | service | `AgendamentoServiceTest`, `AgendamentoControllerTest` (404) |
| ST-12 | DTO + `TratadorDeErros` | `AgendamentoControllerTest` (ausente, "ADIADO"), `TratadorDeErrosTest` (enum genérico) |
| ST-13 | banco (`WHERE status <> 'CANCELADO'`) | `MudancaDeStatusBancoTest` (um agendamento criado pelo teste: o mesmo horário é recusado enquanto está ativo e aceito depois de cancelado) |
| ST-14 | entidade + `@Valid` + service | `AgendamentoTest` (final → transição → motivo), `AgendamentoControllerTest` (dados inválidos antes de não encontrado), `AgendamentoServiceTest` (não encontrado antes das regras) |
| MD-06 | `@Version` + `TratadorDeErros` | `MudancaDeStatusBancoTest` (duas sessões leem o mesmo agendamento; a segunda gravação é recusada), `TratadorDeErrosTest` (409) |

## Riscos
- **R4. MD-06 em duas partes.** A recusa da trava é provada no repositório (`MudancaDeStatusBancoTest`) e o 409, no `TratadorDeErrosTest`. Na T3, o service grava com `saveAndFlush`: a recusa acontece no flush, ainda dentro do método, e o service não a captura, então ela chega ao tratador. Não há teste HTTP de duas requisições simultâneas (como o R5 do plano 03).
- **R1. Testes que gravam no banco real.** O MD-06 só é provado com duas transações de verdade, que comitam. O `MudancaDeStatusBancoTest` grava em agendamentos criados por ele mesmo, apaga só esses ids no fim e reinicia a sequência (como o R2 do plano 03), sem tocar a massa.
- **R2. REALIZADO antes do horário do exame.** Aceito: a spec põe fora de escopo. Fica como melhoria no README.
- **R3. Trava só na janela da requisição (D4).** Um cliente com dados antigos ainda sobrescreve uma mudança feita minutos antes, desde que a transição seja permitida pela tabela. As transições restritas reduzem o estrago: um status final nunca é alterado.
