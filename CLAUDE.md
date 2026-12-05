# CLAUDE.md

Instruções para o Claude Code neste repositório. Responda sempre em português.

## O projeto
API REST de agenda de exames (desafio técnico). O enunciado está resumido nas specs.
O autor precisa entender e saber explicar cada linha entregue: explique decisões e não gere código além da tarefa pedida.

## Antes de qualquer código
1. Leia `docs/specs/00-constituicao.md`. Os princípios dela valem para tudo.
2. Leia a `spec.md` da feature em questão (e o `plan.md` e o `tasks.md`, se existirem).
3. Trabalhe **uma tarefa por vez**. Se algo não estiver na spec, pergunte antes de implementar.
4. Se uma decisão divergir da spec ou do plano, pare e explique. Não mude a spec por conta própria.

## Fluxo de trabalho (SDD)
Para cada feature (pasta em `docs/specs/`), sempre nesta ordem e com aprovação do autor entre os passos:
1. `/plano <feature>`: escreve o `plan.md`. Commit: `docs: plano de <feature>`.
2. `/tarefas <feature>`: escreve o `tasks.md`. Commit: `docs: tarefas de <feature>`.
3. `/implementar <feature> <Tn>`: uma tarefa por vez. Tarefas marcadas [AUTOR] são escritas pelo autor.
4. `/revisar <feature>`: revisão independente antes de cada commit de código.
5. `/explicar <arquivo>`: sempre que o autor pedir.
Nunca pule do spec direto para o código.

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
```

## Regras do código
- Schema só por migration do Flyway (`backend/src/main/resources/db/migration`). `ddl-auto` fica em `validate`. Migration já commitada nunca é editada: correção é uma migration nova.
- Camadas: controller (só HTTP, sem regra) → service (orquestra, transação) → domínio (regras puras) → repository.
- Controllers nunca expõem entidades: DTOs são `record`.
- Lombok em entidade só com anotações explícitas (`@Getter`, `@NoArgsConstructor(access = PROTECTED)`). Nunca `@Data`, nunca `@Setter` público em entidade.
- MapStruct está com `unmappedTargetPolicy=ERROR`: omissão de campo é sempre explícita com `@Mapping(target = ..., ignore = true)`.
- "Agora" vem de um `Clock` injetado. Nunca `LocalDateTime.now()` sem `Clock`.
- Erros saem como `ProblemDetail` com mensagem em português. Erro do cliente nunca vira 500.
- Todo critério de regra de negócio tem teste com o ID no `@DisplayName` (ex.: `"AG-03: ..."`).

## Commits
Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `chore:`, `refactor:`), um por tarefa, em português. Não faça commit nem push sem o autor pedir.

## Registro de uso de IA
Decisões relevantes vão para `docs/USO-DE-IA.md`: o que foi sugerido, o que o autor decidiu e por quê.
