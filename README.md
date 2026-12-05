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

## Como este projeto foi desenvolvido

Spec-Driven Development: para cada feature, primeiro a especificação (`spec.md`), depois o plano técnico (`plan.md`) e as tarefas (`tasks.md`), e só então o código, uma tarefa por commit. Os testes citam o ID do critério de aceite que cobrem. Veja `docs/specs/00-constituicao.md`.
