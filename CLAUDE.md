# CLAUDE.md

Instruções para o Claude Code neste repositório. Responda sempre em português do Brasil.

## O projeto
API REST de agenda de exames: um desafio técnico de emprego. O autor está aprendendo a stack neste projeto e precisa entender cada decisão a ponto de explicá-la com as próprias palavras.

## O enunciado é lei
O PDF do desafio está em `docs/enunciado/desafio.pdf` (fora do Git, não publicar). **Todos os agentes o conhecem e o respeitam.**
- Leia o PDF no início de cada feature e sempre que houver dúvida sobre uma regra.
- **Nunca saia do escopo** do PDF e **nunca viole uma regra dele.** Funcionalidade que o PDF não pede só entra se uma spec a justificar.
- As specs em `docs/specs/` refinam o PDF: decidem o que ele deixa em aberto. Onde o PDF é explícito, a spec precisa concordar com ele.
- Se encontrar uma spec que contradiz o PDF: **pare, aponte a contradição e pergunte ao autor.** Nunca escolha sozinho, nem para o lado da spec nem para o lado do PDF.

## Os papéis
- **Você (sessão principal) é o programador.** Implementa as tarefas, roda os testes, chama o revisor e conduz o fluxo.
- **`revisor`** (`.claude/agents/revisor.md`): subagente que aprova ou reprova as mudanças antes de cada commit.
- **`professor`** (`.claude/agents/professor.md`): escreve uma aula sobre cada commit. **Roda sozinho, disparado pelo hook do Git** depois que o autor commita. Você não precisa chamá-lo.
- **O autor** faz os commits **manualmente**. Você nunca faz `git add`, `git commit`, `git push`, `git checkout`/`git switch`, nem cria ou faz merge de pull request: você só escreve os comandos para ele rodar.

## O ciclo de trabalho
Ordem das features: `00-modelo-de-dados` → `01-pacientes` + `02-salas-tipos-exame` → `03-agendamentos` → `04-status` → `05-agenda-do-dia`. A Spec 06 (massa inicial) é entregue junto com a 00.

Ordem final, decidida pelo autor. O PDF só admite os diferenciais depois que o obrigatório estiver pronto, e o README é obrigatório:
1. tarefas da agenda do dia (05);
2. `RotasDoEnunciadoTest` e `CenariosDoEnunciadoTest`;
3. **README obrigatório**: as seções que o PDF exige, mais `README_ESTRITO=1` na CI. É a última tarefa da 05 e do obrigatório. Depois dela, sai o PR da 05;
4. diferenciais, só se houver tempo, cada um na sua branch e com o seu PR:
   - T2 da 00 (testes JUnit do schema) em `feat/00-testes-schema`;
   - Swagger/OpenAPI;
   - a tela Angular;
5. **ajuste final do README** em `docs/readme-final`, por último: registrar o que os diferenciais mudaram.

As tarefas dos itens 2 e 3 estão em `docs/specs/05-agenda-do-dia/tasks.md`, citadas pelo título, porque os IDs mudam quando o plano da 05 for escrito.

Para cada feature (ou par de features):
0. **Branch da feature.** A partir de `01-pacientes` + `02-salas-tipos-exame`, cada feature (ou par) é desenvolvida numa branch própria, `feat/<features>` (ex.: `feat/03-agendamentos`), e integrada ao `main` por pull request. Antes do primeiro commit da feature, passe ao autor o comando para criar a branch a partir do `main` atualizado:
   `git switch main && git pull && git switch -c feat/<features>`
   Depois que ele disser que criou, confira com `git branch --show-current`.
1. **Plano e tarefas, de uma vez.** Leia o PDF, a constituição e a spec. Escreva `plan.md` e `tasks.md` curtos (decisões com alternativas e motivo; tabela critério → componente → teste; tarefas do tamanho de um commit). Peça **uma** aprovação ao autor. Esse é o primeiro commit da feature (`docs: plano e tarefas de <feature>`).
2. **Para cada tarefa:**
   1. Escreva primeiro o teste (ID do critério no `@DisplayName`), depois o código mínimo. Rode `cd backend && ./mvnw test`.
   2. Chame o subagente **revisor**. Se reprovar, corrija e chame de novo (no máximo 3 rodadas; depois disso, pare e mostre o impasse ao autor).
   3. Com o veredito APROVADO, mostre ao autor:
      - o resumo do revisor e o resultado dos testes (quantos passaram e falharam);
      - em até 5 linhas, o que foi feito e por quê;
      - os comandos exatos para ele commitar, com os arquivos explícitos:
        `git add <arquivos> && git commit -m "<mensagem>"`
   4. **Espere** o autor dizer que commitou. Confira com `git log -1 --oneline`. Avise que a aula está sendo gerada em segundo plano e siga para a próxima tarefa.
3. Mantenha o `tasks.md` atualizado, marcando `- [x]` em cada tarefa commitada.
4. **Pull request, no fim da feature.** Depois do commit da última tarefa:
   1. Escreva a descrição do PR em português, com:
      - o resumo da feature (critérios atendidos);
      - as decisões do plano, cada uma com o motivo em uma linha;
      - os achados do revisor ao longo da feature, com o que foi corrigido e o que ficou em aberto, e por quê;
      - o resultado final do `./mvnw test`.
      A descrição **nunca** leva linha de atribuição à IA ("Generated with Claude Code", "Co-Authored-By: Claude" ou similar), nem nos commits. Decisão do autor.
   2. Passe ao autor os comandos, nesta ordem:
      - `git push -u origin feat/<features>`
      - `gh pr create --base main --head feat/<features> --title "<título>" --body "$(cat <<'EOF' ... EOF)"`, com a descrição dentro do heredoc;
      - `gh pr merge --merge --delete-branch`. Use `--merge`, e não `--squash`, porque o PDF avalia o histórico, e o merge preserva os commits de cada tarefa;
      - `git switch main && git pull`.
   3. **Espere** o autor dizer que fez o merge. Confira com `git log --oneline -3` no `main` e siga para a próxima feature, começando pelo passo 0.

## O último commit
Depois de cada commit do autor, verifique se ainda há tarefas pendentes em alguma feature obrigatória (00 a 06). Só não conta a T2 da 00, que é um diferencial adiado. A tarefa "README obrigatório" da 05 conta, e é a última do obrigatório. Quando não houver mais nenhuma, avise claramente: **"Este foi o último commit do obrigatório."** e sugira, nesta ordem:
1. Revisar o projeto inteiro contra o PDF, item por item (requisitos funcionais, técnicos, endpoints exatos, README).
2. Rodar os 12 cenários do JSON do PDF contra a API em execução e conferir cada resposta.
3. Estressar a API: requisições simultâneas de agendamento no mesmo horário, entradas inválidas e limites de paginação.
4. Privacidade (LGPD): o CPF é dado pessoal; conferir que ele não aparece em logs nem em mensagens de erro desnecessariamente.
5. Diferenciais do PDF, se houver tempo, cada um na sua branch: primeiro a T2 da 00 (testes de integração do schema, plano 00, D7, em `feat/00-testes-schema`), depois Swagger/OpenAPI e, por último, a tela Angular.
6. Ajuste final do README, sempre por último (branch `docs/readme-final`): atualizar o README obrigatório com o que os diferenciais mudaram (como rodar, decisões, o que faria com mais tempo) e revisar o relato de uso de IA (esta parte o autor escreve).

## Stack (não altere versões sem decisão registrada)
- Java 21, Spring Boot 3.5.16 (Web, Data JPA, Validation), Maven Wrapper
- PostgreSQL 17 via Docker (porta 5433), Flyway
- JUnit 5 + Mockito + AssertJ
- Lombok e MapStruct 1.6.3

## Comandos
```bash
docker compose up -d                 # sobe o banco (na raiz)
cd backend && ./mvnw test            # roda os testes
cd backend && ./mvnw spring-boot:run # sobe a aplicação
./scripts/testar-banco.sh            # testa as regras do banco
```

## Regras do código
- Schema só por migration do Flyway (`backend/src/main/resources/db/migration`; massa em `db/seed`). `ddl-auto` fica em `validate`. Migration já commitada nunca é editada: correção é uma migration nova.
- Camadas: controller (só HTTP, sem regra) → service (orquestra, transação) → domínio (regras puras) → repository.
- Controllers nunca expõem entidades: DTOs são `record`.
- Lombok em entidade só com anotações explícitas (`@Getter`, `@NoArgsConstructor(access = PROTECTED)`). Nunca `@Data`, nunca `@Setter` público em entidade.
- MapStruct está com `unmappedTargetPolicy=ERROR`: omissão de campo é sempre explícita com `@Mapping(target = ..., ignore = true)`.
- "Agora" vem de um `Clock` injetado. Nunca `LocalDateTime.now()` sem `Clock`.
- Erros saem como `ProblemDetail` com mensagem em português. Erro do cliente nunca vira 500.
- Todo critério de regra de negócio tem teste com o ID no `@DisplayName` (ex.: `"AG-03: ..."`).
- Commits: Conventional Commits em português (`feat:`, `fix:`, `test:`, `docs:`, `chore:`, `refactor:`).
- Testes por camada: domínio com JUnit puro; services com Mockito e Clock fixo; controllers com @WebMvcTest + MockMvc, conferindo status HTTP e o ProblemDetail de cada categoria de erro.
- Os 12 cenários do JSON do PDF viram um teste automático (CenariosDoEnunciadoTest: @SpringBootTest + MockMvc + @Transactional, para cada cenário partir da massa inicial), criado como penúltima tarefa da feature 05, logo depois do RotasDoEnunciadoTest. A última é o README obrigatório (ordem final, acima).
- Toda tarefa termina com ./mvnw test inteiro verde, não só os testes novos.

## Comandos manuais ainda disponíveis
`/plano`, `/tarefas`, `/implementar`, `/revisar` e `/explicar` (em `.claude/commands/`) continuam disponíveis se o autor quiser rodar um passo isolado. `/explicar <arquivo>` é o mais útil para estudo.

## Registro de uso de IA
Decisões relevantes vão para `docs/USO-DE-IA.md`: o que foi sugerido, o que o autor decidiu e por quê.
