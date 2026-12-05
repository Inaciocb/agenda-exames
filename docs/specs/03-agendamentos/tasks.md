# Tarefas 03: Agendamentos

Plano: [`plan.md`](plan.md). Branch: `feat/03-agendamentos`. Cada tarefa termina com `./mvnw test` inteiro verde e passa pelo revisor antes do commit.

- [x] **T1 - Categoria "regra de negócio" (422)**
  - **Critérios:** base de AG-07 e AG-08 (plano 01, D2).
  - **Arquivos:** `comum/erro/RegraDeNegocioException`, handler no `TratadorDeErros` (título "Regra de negócio"), caso novo no `TratadorDeErrosTest`.
  - **Commit:** `feat: categoria de erro regra de negócio (422)`

- [x] **T2 - Entidade Agendamento e fábrica**
  - **Critérios:** AG-01 (fim e status), AG-07, AG-08; MD-02 para `agendamento`.
  - **Arquivos:** `agendamento/StatusAgendamento`, `agendamento/Agendamento`; teste `AgendamentoTest` (JUnit puro).
  - **Commit:** `feat: entidade de agendamento com cálculo do fim`

- [x] **T3 - Consultas de conflito**
  - **Critérios:** AG-02 a AG-06.
  - **Arquivos:** `agendamento/AgendamentoRepository`; teste `AgendamentoRepositoryTest` (`@DataJpaTest` contra o PostgreSQL, só leitura da massa).
  - **Commit:** `feat: consultas de conflito de sala e de paciente`

- [x] **T4 - Service de agendamento**
  - **Critérios:** AG-01 a AG-11.
  - **Arquivos:** `AgendamentoService`, `AgendamentoMapper`, `NovoAgendamentoRequest`, `AgendamentoResponse`; teste `AgendamentoServiceTest` (Mockito, Clock fixo, mapper real).
  - **Commit:** `feat: service de agendamento com a ordem das validações`

- [ ] **T5 - Rota POST /agendamentos**
  - **Critérios:** AG-01, AG-07 a AG-10 no HTTP.
  - **Arquivos:** `AgendamentoController`; teste `AgendamentoControllerTest` (`@WebMvcTest`: 201 com corpo STRICT; 400, 404, 409 e 422 com `ProblemDetail`); inclui o par do AG-11 "dados inválidos antes de não encontrado", que só o HTTP prova.
  - **Commit:** `feat: rota POST /agendamentos`

- [ ] **T6 - Corrida tratada pelo banco (AG-12)**
  - **Critérios:** AG-12.
  - **Arquivos:** `ex_agendamento_sala` e `ex_agendamento_paciente` no mapa do `TratadorDeErros` (com o plano B do R1, se preciso); testes `AgendamentoConstraintTest` (`@DataJpaTest` real, reinicia a sequência no fim, R2) e caso novo no `TratadorDeErrosTest`.
  - **Acréscimo da revisão da T3:** o `AgendamentoConstraintTest` também prova a ordenação do D4. Ele grava um agendamento novo, que começa mais cedo que um existente mas foi gravado depois, e confere que a consulta devolve o que começa mais cedo. O `AgendamentoRepositoryTest` só lê e não consegue provar isso, porque na massa a ordem de gravação coincide com a de início.
  - **Commit:** `feat: conflito de agendamento garantido pelo banco vira 409`
