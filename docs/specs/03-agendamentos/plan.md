# Plano 03: Agendamentos

Spec: [`spec.md`](spec.md). Depende de: constituição (§3, §5, §6, §7, §8), plano 00 (V1: `ex_agendamento_sala`, `ex_agendamento_paciente`, D4, D5), plano 01 (D2 códigos HTTP, D3/D4 tratador de erros, D10 entidades por fábrica).

O que o PDF diz e a spec segue:
- o fim é calculado: início + duração do tipo de exame;
- o intervalo é semiaberto: um exame que termina às 09:15 não conflita com um que começa às 09:15;
- cancelados não contam, nem para a sala nem para o paciente;
- não se agenda no passado nem em sala inativa;
- todo agendamento nasce `AGENDADO`.

O PDF deixa o método HTTP a critério do candidato e não fixa códigos HTTP nem regras de concorrência.

## Rota

| Rota | Método | Sucesso |
|---|---|---|
| `/agendamentos` | `POST` | `201 Created`, corpo `AgendamentoResponse`, sem `Location` |

Não há `GET /agendamentos/{id}` no PDF; pelo mesmo motivo da sala (plano 01, Rotas), o `201` vai sem `Location`.

## Componentes

| Componente | Camada | Critérios |
|---|---|---|
| `comum.erro.RegraDeNegocioException` + handler `422` no `TratadorDeErros` | Comum | AG-07, AG-08 (e ST-* da spec 04) |
| `agendamento.StatusAgendamento` (enum) | Domínio | AG-01 |
| `agendamento.Agendamento` (entidade, fábrica `agendar`) | Domínio | AG-01, AG-07, AG-08; MD-02 |
| `agendamento.AgendamentoRepository` (`primeiroConflitoNaSala`, `primeiroConflitoDoPaciente`) | Repository | AG-02 a AG-06 |
| `AgendamentoService`, `AgendamentoMapper`, `NovoAgendamentoRequest`, `AgendamentoResponse` (+ resumos aninhados) | Service / DTO | AG-01 a AG-11 |
| `AgendamentoController` | Controller | AG-01, AG-10 |
| Mapa de constraints do `TratadorDeErros`: `ex_agendamento_sala` e `ex_agendamento_paciente` → 409 | Comum | AG-12 |

## Decisões

**D1. Ordem das validações (AG-11), cada uma num lugar só.**
1. `@Valid` no DTO: dados inválidos, 400.
2. Service busca paciente, sala e tipo de exame, nesta ordem (a ordem dos campos): não encontrado, 404.
3. Fábrica `Agendamento.agendar(...)`: passado e sala inativa, nesta ordem, regra de negócio, 422.
4. Service consulta o conflito de sala e depois o de paciente: conflito, 409.
5. `saveAndFlush`: o banco é a última barreira (D5).
- Alternativa: validar tudo no service. Descartada: passado e sala inativa são regras puras (constituição §5, domínio) e ficam testáveis com JUnit puro.

**D2. "Agora" e passado (AG-08).** `LocalDateTime.now(clock)`, com o `Clock` da clínica (America/Sao_Paulo). O `inicio` precisa ser **estritamente depois** de agora; igual a agora é recusado, como a spec decide.

**D3. Entidade `Agendamento`.**
- `@ManyToOne(fetch = LAZY)` para `Paciente`, `Sala` e `TipoExame`;
- `inicio` e `fim` como `LocalDateTime` (colunas `TIMESTAMP` sem fuso);
- `status` com `@Enumerated(STRING)`;
- `motivoCancelamento` mapeado já agora, porque sai na resposta, sempre `null` nesta feature.
- **`versao` (`@Version`) fica para a spec 04**, onde ela tem uso. O `validate` só confere as colunas mapeadas, e o banco preenche `versao` com o `DEFAULT 0`.
- Fábrica `agendar(paciente, sala, tipoExame, inicio, agora)`: confere passado e sala inativa (D1), calcula `fim = inicio + duracaoMinutos` e nasce `AGENDADO`.

**D4. Consulta de conflito (AG-02 a AG-06).** Duas consultas JPQL no repository (`@Query`), uma por sala e outra por paciente, que devolvem o conflito que **começa mais cedo** (a spec pede citar esse):
`status <> CANCELADO and inicio < :fim and fim > :inicio order by inicio limit 1`, devolvendo `Optional`.
- Alternativa: consulta derivada pelo nome (`findFirstBySalaIdAndStatusNotAndInicioLessThan...`). Descartada na revisão da T3: o nome fica enorme, os parâmetros `inicio` e `fim` têm o mesmo tipo e podem ser trocados sem erro de compilação, e o status ignorado vira parâmetro. Com `@Query`, os parâmetros são nomeados e a regra fica escrita no próprio método.
- É a mesma condição da sobreposição da spec e do `tsrange '[)'` do banco: encostar não conflita.
- Alternativa: uma consulta só para os dois casos. Descartada: a mensagem e a prioridade são diferentes (sala antes de paciente, AG-11).

**D5. Concorrência (AG-12).** A consulta do D4 não basta sozinha: duas requisições simultâneas podem passar pela consulta antes de gravar. As constraints `EXCLUDE` da V1 recusam a segunda gravação.
- O service grava com `saveAndFlush`, dentro da transação, para a violação aparecer no service e virar `DataIntegrityViolationException`.
- O `TratadorDeErros` traduz `ex_agendamento_sala` em 409 "A sala já tem um exame nesse horário" e `ex_agendamento_paciente` em 409 "O paciente já tem um exame nesse horário". Sem os horários: a mensagem do banco não é usada (plano 01, D4).
- **Deadlock (achado da revisão da T6):** numa corrida exata, o PostgreSQL pode abortar uma das transações com deadlock (40P01) em vez de violação de exclusão (23P01). O Spring entrega `CannotAcquireLockException`; o `TratadorDeErros` traduz qualquer `PessimisticLockingFailureException` em 409 "Outra operação disputou os mesmos dados ao mesmo tempo. Tente de novo.", para não virar 500. Sem teste ponta a ponta (R5): a janela é de microssegundos.
- A leitura do nome na mensagem (R1) só vale para `SQLException` com SQLState 23P01.
- Alternativa: trava pessimista (`SELECT ... FOR UPDATE`) ou isolamento `SERIALIZABLE`. Descartadas: o banco já garante a regra com as constraints da V1 (constituição §8), sem travar a tabela.

**D6. Mensagens.** Seguem o PDF e a spec:

| Critério | Status | Mensagem |
|---|---|---|
| AG-09 | 404 | "Paciente 99 não encontrado", "Sala 99 não encontrada", "Tipo de exame 99 não encontrado" |
| AG-08 | 422 | "Não é permitido agendar no passado" |
| AG-07 | 422 | "A sala 'Sala RX 2' está inativa" |
| AG-02 | 409 | "A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15" |
| AG-05 | 409 | "O paciente já tem um exame entre 09:00 e 09:30 em outra sala" |
| AG-12 | 409 | as duas mensagens sem horário do D5 |

- O horário sai como `HH:mm`, como no PDF.
- "O paciente", e não "a paciente": a mensagem não deduz o gênero pelo nome.
- "em outra sala" é sempre verdade: se fosse a mesma sala, o conflito de sala viria antes (AG-11).

**D7. Resposta.** `AgendamentoResponse(id, paciente{id, nome}, sala{id, nome}, tipoExame{id, nome, duracaoMinutos}, inicio, fim, status, motivoCancelamento)`, com os resumos como records aninhados. O MapStruct monta a resposta dentro da transação do service, porque as associações são `LAZY` e o `open-in-view` está desligado.

**D8. `inicio` sem fuso, lido de forma estrita (AG-10).** `@JsonFormat(lenient = FALSE)` no `inicio`. Achado da revisão da T5: por padrão o Jackson descarta um `Z` final e grava `08:30Z` como 08:30 da clínica, 3 horas fora do pedido, sem erro. Com a leitura estrita, `Z` e offsets viram 400 "Valor inválido para o campo inicio.", como a constituição pede (ISO-8601 sem fuso).
- Efeito colateral aceito: `"inicio": ""` deixa de virar `null` ("é obrigatório") e passa a sair como "Valor inválido para o campo inicio.". Continua 400 indicando o campo.
- Alternativa: aceitar e documentar. Descartada: erro silencioso de horário num agendamento.

## Rastreabilidade

| Critério | Componente | Teste |
|---|---|---|
| AG-01 | fábrica `agendar`, service, controller | `AgendamentoTest` (fim, status), `AgendamentoServiceTest`, `AgendamentoControllerTest` (201, corpo STRICT) |
| AG-02 | `primeiroConflitoNaSala`, service | `AgendamentoRepositoryTest` (08:10 cita 08:00–08:15; as quatro formas de sobreposição: contém, contido, começa antes, idêntico), `AgendamentoConstraintTest` (ordenação por início, gravando fora de ordem), `AgendamentoServiceTest` (mensagem) |
| AG-03 | consultas do D4 | `AgendamentoRepositoryTest` (08:30–09:00 e 09:30–09:45 na Sala US 1: sem conflito) |
| AG-04 | consulta de sala | `AgendamentoRepositoryTest` (Sala RX 1 às 08:30: o cancelado não conta) |
| AG-05 | `primeiroConflitoDoPaciente`, service | `AgendamentoRepositoryTest`, `AgendamentoServiceTest` (mensagem) |
| AG-06 | consulta de paciente | `AgendamentoRepositoryTest` (paciente 4 às 08:30: o cancelado não conta) |
| AG-07 | fábrica `agendar` | `AgendamentoTest`, `AgendamentoControllerTest` (422) |
| AG-08 | fábrica `agendar` + `Clock` | `AgendamentoTest` (antes de agora e igual a agora), `AgendamentoServiceTest` (Clock fixo) |
| AG-09 | service | `AgendamentoServiceTest` (os três), `AgendamentoControllerTest` (404) |
| AG-10 | `NovoAgendamentoRequest` | `AgendamentoControllerTest` (cada campo ausente; `inicio` inválido ou com fuso, D8) |
| AG-11 | service + fábrica | uma requisição que viola duas regras para cada par vizinho da ordem: dados inválidos → não encontrado no `AgendamentoControllerTest`; paciente → sala → tipo (404), não encontrado → passado, sala inativa → conflito de sala e conflito de sala → conflito de paciente no `AgendamentoServiceTest`; passado → sala inativa no `AgendamentoTest` |
| AG-12 | constraints da V1 + `TratadorDeErros` | `scripts/testar-banco.sh` (já cobre a corrida no banco); `AgendamentoConstraintTest` (`@DataJpaTest` real: gravar um conflito por fora do service vira `DataIntegrityViolationException` com o nome `ex_agendamento_*`); `TratadorDeErrosTest` (nome → 409) |
| MD-02 | entidade | `AgendaExamesApplicationTests` (`validate` da tabela `agendamento`) |

## Riscos
- **R1. Nome da constraint de exclusão.** O código 23P01 (violação de exclusão) pode não ter o nome extraído pelo Hibernate 6.6, como os 23505 e 23514 têm. Sem o nome, a corrida cairia no 409 genérico, que ainda é correto, mas sem a mensagem clara. O `AgendamentoConstraintTest` confere isso no banco real; se o nome vier nulo, o `TratadorDeErros` passa a ler o nome da mensagem do PostgreSQL (`violates exclusion constraint "..."`).
  - **Confirmado na T6:** o Hibernate 6.6 entrega o nome nulo para o 23P01. A extração foi para `comum.erro.NomeDaConstraint`, usada pelo `TratadorDeErros` e pelo `AgendamentoConstraintTest`. Ela tenta primeiro o nome do Hibernate e só depois a mensagem, da qual tira só o nome, nunca os valores.
- **R2. Ids gastos por testes que gravam (R7 do plano 01).** O `AgendamentoConstraintTest` grava e falha. O `nextval` do `IDENTITY` não volta no rollback. Por isso o teste reinicia a sequência de `agendamento` no fim (`setval` para o maior id, que não é desfeito pelo rollback). O `AgendamentoRepositoryTest` só lê.
- **R3. Exame que atravessa a meia-noite.** A mensagem usa só `HH:mm`. Um conflito de 23:50 a 00:20 sairia "entre 23:50 e 00:20", sem a data. Aceito: nenhum cenário do PDF passa da meia-noite, e o horário de funcionamento está fora de escopo.
- **R4. Segundos e frações no `inicio`.** O PDF usa `HH:mm:ss` com segundos zerados. A API aceita qualquer `LocalDateTime` válido, inclusive com segundos. A spec não pede arredondar, então o valor é gravado como veio.
- **R5. Concorrência ponta a ponta.** Não há teste JUnit com duas requisições HTTP simultâneas: a corrida é garantida pelo banco (testada no `testar-banco.sh`); o nome extraído no banco real, pelo `AgendamentoConstraintTest`; e a tradução para 409, pelo `TratadorDeErrosTest`. O teste de estresse com requisições simultâneas está previsto no item 3 da revisão final do CLAUDE.md.
