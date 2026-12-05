# Tarefas 05: Agenda do dia

Spec: [`spec.md`](spec.md).

Estas tarefas foram definidas **antes** do plano da feature 05, junto com a CI (`docs/ci/plan.md`). Quando o plano da 05 for escrito, as tarefas da agenda do dia entram **antes** destas.

Ordem final, decidida pelo autor (CLAUDE.md). O PDF só admite os diferenciais depois do obrigatório, e o README é obrigatório:
1. tarefas da agenda do dia;
2. `RotasDoEnunciadoTest` e `CenariosDoEnunciadoTest`;
3. README obrigatório, a última tarefa desta feature e do obrigatório. Depois dele, sai o PR da 05.

Os IDs `Tn-2`, `Tn-1` e `Tn` são provisórios: o plano da 05 vai renumerá-los. O CLAUDE.md cita estas tarefas pelo título.

- [ ] **Tn-2 - `RotasDoEnunciadoTest`: as rotas expostas são exatamente as do PDF**
  - **Critério:** "Implemente exatamente estas rotas" (PDF, Endpoints).
  - **Como:** `@SpringBootTest`. Lê as rotas do `RequestMappingHandlerMapping` e confere que o conjunto (método + caminho) é exatamente:
    - `POST /pacientes`
    - `GET /pacientes/{id}`
    - `POST /salas`
    - `POST /tipos-exame`
    - `POST /agendamentos`
    - `/agendamentos/{id}/status`
    - `GET /agendamentos`

    O `/error` do Spring fica de fora. O método de `/agendamentos/{id}/status` é o decidido no plano 04. Se o diferencial Swagger entrar, as rotas do springdoc (`/v3/api-docs`, `/swagger-ui`) também ficam de fora.
  - **Commit:** `test: rotas expostas são exatamente as do enunciado`

- [ ] **Tn-1 - `CenariosDoEnunciadoTest`: os 12 cenários do JSON do PDF**
  - **Critério:** cada cenário do JSON de exemplo do PDF, com a resposta ou a recusa esperada.
  - **Como:** `@SpringBootTest` + MockMvc + `@Transactional`. Cada cenário parte da massa inicial e é desfeito ao final.
    - **Cuidado (R7 do plano 01):** o rollback não devolve o número da sequência `IDENTITY`, e os cenários "Agendar no horário de um agendamento cancelado" e "Cadastrar paciente válido" esperam o id 5.
    - Por isso as sequências são reiniciadas antes de cada cenário: `setval` para o maior id da massa.
    - **`Clock` fixo de teste:** os cenários usam datas de 2027 como "futuro". Com o relógio real, a CI ficaria vermelha quando essas datas passassem. O teste substitui o `Clock` por um fixo, anterior às datas do PDF (constituição §7: testes determinísticos).
  - **Commit:** `test: os 12 cenários do enunciado`

- [ ] **Tn - README obrigatório e checagem estrita do README na CI** (última tarefa da 05 e do obrigatório)
  - **Critério:** README com:
    - como subir o banco e rodar a aplicação;
    - como rodar os testes;
    - as decisões;
    - o que faria com mais tempo;
    - o uso de IA (PDF, Requisitos técnicos e Entrega).

    A parte do uso de IA quem escreve é o autor.
  - **Como:**
    - completar as seções do README;
    - ligar `README_ESTRITO=1` no job `requisitos-do-enunciado` do `.github/workflows/ci.yml`.
  - **Por que só agora:** até aqui, o `scripts/verificar-requisitos.sh` trata as seções do README que faltam como aviso (⚠️), sem derrubar o build (decisão C4 do `docs/ci/plan.md`).
  - **Por que antes dos diferenciais:** o PDF só admite os diferenciais depois que o obrigatório estiver pronto. Se o prazo acabar no meio deles, a entrega já tem o README completo.
  - **Commit:** `docs: README obrigatório e checagem estrita do README na CI`

## Depois do obrigatório (fora desta feature)
Não são tarefas da 05 e não contam para "o último commit do obrigatório":
- diferenciais, se houver tempo, cada um na sua branch: T2 da 00 em `feat/00-testes-schema`, Swagger/OpenAPI e a tela Angular;
- ajuste final do README em `docs/readme-final`, por último: registrar o que os diferenciais mudaram.
