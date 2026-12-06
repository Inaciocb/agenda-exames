# Tarefas 04: Status do agendamento

Plano: [`plan.md`](plan.md). Branch: `feat/04-status`. Cada tarefa termina com `./mvnw test` inteiro verde e passa pelo revisor antes do commit.

- [x] **T1 - Máquina de estados no domínio**
  - **Critérios:** ST-01 a ST-10, ST-14 (a parte do domínio).
  - **Arquivos:** `StatusAgendamento` (transições permitidas), `Agendamento.mudarStatus`; teste `AgendamentoTest` (JUnit puro).
  - **Commit:** `feat: máquina de estados do agendamento`

- [x] **T2 - Mudanças simultâneas e liberação do horário no banco**
  - **Critérios:** MD-06, ST-13.
  - **Arquivos:** `@Version` em `Agendamento`; handler 409 de `OptimisticLockingFailureException` no `TratadorDeErros`; testes `MudancaDeStatusBancoTest` (PostgreSQL real, limpa o que grava, R1) e caso novo no `TratadorDeErrosTest`.
  - **Commit:** `feat: trava otimista nas mudanças de status`

- [ ] **T3 - Service de mudança de status**
  - **Critérios:** ST-01 a ST-11, ST-14.
  - **Arquivos:** `MudarStatusRequest`, `AgendamentoService.mudarStatus`; teste `AgendamentoServiceTest` (Mockito).
  - **Commit:** `feat: service de mudança de status`

- [ ] **T4 - Rota PATCH /agendamentos/{id}/status**
  - **Critérios:** ST-01, ST-05, ST-08, ST-11, ST-12, ST-14 no HTTP.
  - **Arquivos:** `AgendamentoController`; valores aceitos do enum no `TratadorDeErros`; testes `AgendamentoControllerTest` e `TratadorDeErrosTest`.
  - **Commit:** `feat: rota PATCH /agendamentos/{id}/status`
