# Plano 05: Agenda do dia

Spec: [`spec.md`](spec.md). Depende de: constituição (§3, §5, §6), plano 00 (`idx_agendamento_inicio`, MD-07), plano 01 (D2 códigos HTTP, D3 tratador de erros), plano 03 (`AgendamentoResponse`), plano 04 (D5 valores aceitos de enum), `docs/ci/plan.md` (C3, C4).

O que o PDF diz e a spec segue:
- "Listar os agendamentos de um dia, com filtro opcional por sala e por status, ordenados pelo horário de início"; "A listagem deve ser paginada";
- rota `/agendamentos?data=2027-12-10&salaId=1&status=AGENDADO&page=0&size=20`; o método fica a critério do candidato;
- cenário 12: `data=2027-12-10&salaId=1&page=0&size=20` devolve os ids 1, 2 e 4 (o cancelado aparece, com o motivo), com `pagina`, `tamanho`, `totalElementos: 3`, `totalPaginas: 1`.

O PDF não fixa padrões nem limites de `page` e `size`, nem o desempate da ordem: a spec decide (AGD-06, AGD-08).

## Rota

| Rota | Método | Sucesso |
|---|---|---|
| `/agendamentos` | `GET` | `200 OK`, corpo `PaginaResponse<AgendamentoResponse>` |

Parâmetros: `data` (obrigatório, `yyyy-MM-dd`), `salaId`, `status`, `page` (padrão 0), `size` (padrão 20).

## Componentes

| Componente | Camada | Critérios |
|---|---|---|
| `AgendamentoRepository.agendaDoDia(de, ate, salaId, status, pageable)` | Repository | AGD-01 a AGD-07, AGD-09, AGD-10, AGD-12; MD-07 |
| `comum.PaginaResponse<T>` | DTO | formato da spec |
| `AgendamentoService.agendaDoDia(...)` | Service | AGD-06, AGD-07, AGD-08 (limite do deslocamento), AGD-09 |
| `AgendamentoController` (`GET`) + parâmetros inválidos no `TratadorDeErros` | Controller / Comum | AGD-08, AGD-11 |

## Decisões

**D1. Uma consulta JPQL com filtros opcionais.**
`where a.inicio >= :de and a.inicio < :ate and (:salaId is null or a.sala.id = :salaId) and (:status is null or a.status = :status)`, com `join fetch` de paciente, sala e tipo de exame e uma `countQuery` separada para o total.
- `join fetch`: a resposta mostra os três resumos; sem ele, seriam até 3 consultas extras por item da página (N+1).
- Alternativas: quatro métodos derivados (um por combinação de filtros), descartada pela repetição; `Specification`, descartada: mais código para dois filtros opcionais.
- Usa o `idx_agendamento_inicio` da V1 pelo intervalo de `inicio` (MD-07).

**D2. "Do dia" = `[data 00:00, data+1 00:00)` (AGD-09).** O service calcula o intervalo; a consulta compara `inicio` sem funções, para o índice valer. Um exame das 23:50 às 00:20 pertence ao dia em que começa.

**D3. Ordem fixa: `inicio`, depois `id` (AGD-06).** O service monta o `PageRequest` com `Sort.by("inicio", "id")`. A API não aceita `sort` do cliente: o PDF pede a ordem pelo início, e o desempate pelo id deixa a paginação estável.

**D4. Paginação (AGD-07, AGD-08).**
- `page` padrão 0, `size` padrão 20; `page` < 0, `size` < 1 ou `size` > 100 → 400 indicando o parâmetro. Os limites são inclusivos: `size` 1 e 100 são aceitos.
- `@Min`/`@Max` direto nos `@RequestParam`, **sem** `@Validated` na classe: o Spring MVC 6.1+ valida sozinho e lança `HandlerMethodValidationException`, que o `TratadorDeErros` transforma em 400 com `campos`. Alternativa descartada (achado da revisão da T3): `@Validated` na classe. Ele troca o mecanismo pelo do Spring AOP, que lança `ConstraintViolationException`; ela cairia no 500 genérico.
- Deslocamento grande demais (`page × size` acima do maior `int`, o limite do Hibernate): 400 "A página pedida está além do limite.", em vez de 500. Não está na spec; decorre da constituição §6 (erro do cliente nunca vira 500).
- Página depois da última: `conteudo: []`, com os totais certos (como o Spring Data devolve).

**D5. Resposta `PaginaResponse<T>(conteudo, pagina, tamanho, totalElementos, totalPaginas)`**, em `comum`, montada a partir do `Page` do Spring Data. Os nomes em português seguem o PDF; o `Page` do Spring não é exposto (o formato dele muda entre versões e é em inglês).

**D6. Parâmetros inválidos (AGD-11).** O `TratadorDeErros` ganha:
- `data` ausente: 400 "O parâmetro data é obrigatório.";
- `data`, `salaId` ou `status` com formato inválido: 400 "Valor inválido para o parâmetro X." (já existe); para `status`, mais " Valores aceitos: ..." (como o D5 do plano 04);
- `page`/`size` fora do limite: 400 com `campos` (parâmetro e mensagem), como os erros de validação do corpo.

**D7. Sala inexistente no filtro (AGD-12):** lista vazia, sem consultar a sala. É filtro, não busca.

## Rastreabilidade

| Critério | Componente | Teste |
|---|---|---|
| AGD-01, AGD-02 | consulta | `AgendaDoDiaRepositoryTest` (sala 1: ids 1, 2, 4; o 4 com motivo), `CenariosDoEnunciadoTest` (cenário 12) |
| AGD-03, AGD-04, AGD-05 | consulta | `AgendaDoDiaRepositoryTest` |
| AGD-06 | ordem do service | `AgendaDoDiaRepositoryTest` (mesmo início em salas diferentes, gravados fora de ordem: desempate pelo id), `AgendamentoServiceTest` (o `Sort`) |
| AGD-07 | `PageRequest` + `PaginaResponse` | `AgendaDoDiaRepositoryTest` (`size=2&page=1`), `AgendamentoServiceTest` (totais) |
| AGD-08 | controller + service | `AgendamentoControllerTest` (page -1, size 0 e 101), `AgendamentoServiceTest` (deslocamento) |
| AGD-09 | intervalo do service | `AgendaDoDiaRepositoryTest` (00:00 do dia entra; 00:00 do dia seguinte não), `AgendamentoServiceTest` |
| AGD-10, AGD-12 | consulta | `AgendaDoDiaRepositoryTest` |
| AGD-11 | `TratadorDeErros` | `AgendamentoControllerTest` (data ausente e inválida; salaId e status inválidos) |
| MD-07 | `idx_agendamento_inicio` (V1) | já coberto pela 00 (`testar-banco.sh`) |

## Riscos
- **R1. `:param is null` com o PostgreSQL.** Parâmetro nulo sem tipo pode dar erro de tipo no driver. O `AgendaDoDiaRepositoryTest` roda no banco real com e sem cada filtro; se falhar, troca para `Specification`. **Resolvido na T1:** funciona com o Hibernate 6.6 e o PostgreSQL 17, com e sem cada filtro.
- **R2. Testes que gravam.** O teste de desempate (AGD-06) grava dois agendamentos com o mesmo início. Usa a transação de teste (rollback) e reinicia a sequência no fim (R2 do plano 03).
- **R3. `size` máximo 100.** Uma agenda de dia com mais de 100 exames exige mais de uma página. Aceito: é o propósito da paginação.
