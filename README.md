# Mini agenda de exames

API REST de agenda de exames para uma clínica de diagnóstico por imagem (desafio técnico).

> README em construção. As seções de decisões, testes e "o que faria com mais tempo" serão completadas ao longo do projeto.

## Estrutura do repositório

```
docker-compose.yml   PostgreSQL 17 de desenvolvimento
docs/specs/          especificações (Spec-Driven Development): constituição + uma pasta por feature
docs/USO-DE-IA.md    registro de como a IA foi usada
backend/             API Spring Boot (Maven)
frontend/            tela Angular (opcional, se houver tempo)
```

## Stack

| Item | Versão |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.16 (Web, Data JPA, Validation) |
| PostgreSQL | 17 (Docker) |
| Flyway | 11.7.2 (gerenciado pelo Spring Boot) |
| JUnit | 5 (Jupiter 5.12.2) + Mockito 5.17.0 |
| Lombok | 1.18.46 (gerenciado pelo Spring Boot) |
| MapStruct | 1.6.3 |
| Maven | via Maven Wrapper |

## Pré-requisitos

- Java 21
- Docker (com Docker Compose)
- Maven 3.9+ (ou o wrapper `./mvnw` incluso em `backend/`)

## Subir o banco

```bash
docker compose up -d
```

O PostgreSQL fica em `localhost:5433` (banco `agenda_exames`, usuário e senha `agenda`).
A porta 5433 evita conflito com um PostgreSQL instalado localmente na 5432.

## Rodar a aplicação

```bash
cd backend
./mvnw spring-boot:run
```

O Flyway aplica as migrations no start. O Hibernate só valida o schema (`ddl-auto=validate`).

## Rodar os testes

Na raiz do projeto, com o banco no ar (`docker compose up -d`):

```bash
(cd backend && ./mvnw test)   # testes JUnit
./scripts/testar-banco.sh     # regras garantidas pelo banco
```

### Exceção registrada: testes do banco fora do JUnit, por enquanto

A constituição (`docs/specs/00-constituicao.md`, §3) pede testes de integração com o PostgreSQL de verdade, em JUnit, para o que só o banco garante: as constraints, a concorrência (AG-12) e as migrations. **Hoje essa exigência da §3 só está cumprida em parte.** Por causa do prazo de entrega, os testes JUnit do schema (plano 00, decisão D7) foram adiados para depois do obrigatório. Eles são a tarefa T2 da feature 00.

Até lá, quem verifica o banco é o `scripts/testar-banco.sh`. Ele cria um banco separado (`agenda_teste`), aplica as migrations e roda 36 casos, entre eles:
- a recusa de cada constraint nomeada (CHECK, UNIQUE e EXCLUDE); as restrições NOT NULL não têm caso próprio;
- duas gravações simultâneas com horários sobrepostos na mesma sala, das quais só uma pode ser aceita;
- a massa inicial comparada campo a campo com o JSON do enunciado.

O que essa exceção custa:
- O script roda à mão, fora do `./mvnw test`, e não usa `@DisplayName` com o ID do critério.
- O script aplica as migrations com `psql`, não pelo Flyway. Quem passa as migrations pelo Flyway é o `./mvnw test`, que usa o banco de desenvolvimento (`agenda_exames`). Ele só aplica a V1 e a V2 do zero se o banco estiver vazio; para isso, rode antes `docker compose down -v && docker compose up -d` (apaga o banco de desenvolvimento; o Flyway recria as tabelas e a massa inicial, mas o que foi cadastrado à mão se perde).
- Alguns critérios do modelo de dados ainda não têm verificação nenhuma: MD-02, MD-05, MD-06, MD-07 e SEED-04.

A situação de cada critério está em `docs/specs/00-modelo-de-dados/plan.md` (risco R13), e a decisão está em `docs/USO-DE-IA.md` (D-006). A constituição não foi alterada: a §3 continua valendo, e a T2 é o que falta para cumpri-la.

## Como este projeto foi desenvolvido

Spec-Driven Development: para cada feature, primeiro a especificação (`spec.md`), depois o plano técnico (`plan.md`) e as tarefas (`tasks.md`), e só então o código, uma tarefa por commit. Os testes citam o ID do critério de aceite que cobrem. Veja `docs/specs/00-constituicao.md`.
