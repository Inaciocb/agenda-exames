# Mini agenda de exames

API REST de agenda de exames para uma clínica de diagnóstico por imagem (desafio técnico).

## Estrutura do repositório

```
docker-compose.yml   PostgreSQL 17 de desenvolvimento
docs/specs/          especificações (Spec-Driven Development): constituição + uma pasta por feature
docs/USO-DE-IA.md    registro de como a IA foi usada
backend/             API Spring Boot (Maven)
scripts/             testar-banco.sh (regras do banco) e verificar-requisitos.sh (requisitos do PDF)
.github/workflows/   CI (GitHub Actions)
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

### O que os testes cobrem

- **Regras de negócio:** cada critério de aceite das specs 01 a 05 tem teste com o ID no `@DisplayName` (ex.: `AG-03: ...`). Domínio com JUnit puro; services com Mockito e `Clock` fixo; controllers com `@WebMvcTest`, conferindo o status HTTP e o `ProblemDetail` de cada erro.
- **Banco real:** o `validate` do schema, as consultas, as constraints de exclusão, a trava otimista e a agenda do dia rodam contra o PostgreSQL (`@SpringBootTest`/`@DataJpaTest`). Os testes que gravam desfazem o que gravam e devolvem as sequências ao maior id.
- **Todos os testes de banco partem da massa inicial** e usam o banco de desenvolvimento. Se você cadastrou algo à mão (inclusive pelos exemplos de `curl` abaixo), recrie o banco antes de rodar os testes: `docker compose down -v && docker compose up -d`.
- **Enunciado:** `RotasDoEnunciadoTest` confere que as rotas expostas são exatamente as do PDF; `CenariosDoEnunciadoTest` roda os 12 cenários do JSON do PDF contra a aplicação inteira, cada um partindo da massa inicial. Se o banco não estiver só com a massa, ele para com uma mensagem dizendo isso.
- **CI:** o GitHub Actions roda `./mvnw test`, o `scripts/testar-banco.sh` e o `scripts/verificar-requisitos.sh` (requisitos técnicos do PDF que nenhum teste JUnit pega) em todo pull request.

### Exceção registrada: testes do banco fora do JUnit, por enquanto

A constituição (`docs/specs/00-constituicao.md`, §3) pede testes de integração com o PostgreSQL de verdade, em JUnit, para o que só o banco garante: as constraints, a concorrência (AG-12) e as migrations. **Hoje essa exigência da §3 só está cumprida em parte.** Por causa do prazo de entrega, os testes JUnit do schema (plano 00, decisão D7) foram adiados para depois do obrigatório. Eles são a tarefa T2 da feature 00.

Até lá, o `scripts/testar-banco.sh` cobre o que os testes JUnit ainda não cobrem. Ele cria um banco separado (`agenda_teste`), aplica as migrations e roda 36 casos, entre eles:
- a recusa de cada constraint nomeada (CHECK, UNIQUE e EXCLUDE); as restrições NOT NULL não têm caso próprio;
- duas gravações simultâneas com horários sobrepostos na mesma sala, das quais só uma pode ser aceita;
- a massa inicial comparada campo a campo com o JSON do enunciado.

O que essa exceção custa:
- O script roda fora do `./mvnw test` (à mão ou na CI, em todo pull request) e não usa `@DisplayName` com o ID do critério.
- O script aplica as migrations com `psql`, não pelo Flyway. Quem passa as migrations pelo Flyway é o `./mvnw test`, que usa o banco de desenvolvimento (`agenda_exames`). Ele só aplica a V1 e a V2 do zero se o banco estiver vazio; para isso, rode antes `docker compose down -v && docker compose up -d` (apaga o banco de desenvolvimento; o Flyway recria as tabelas e a massa inicial, mas o que foi cadastrado à mão se perde).
- Alguns critérios do modelo de dados ainda não têm verificação nenhuma: MD-05, MD-07 e SEED-04. (MD-02 e MD-06 já têm teste JUnit: `AgendaExamesApplicationTests` e `MudancaDeStatusBancoTest`.)

A situação de cada critério está em `docs/specs/00-modelo-de-dados/plan.md` (risco R13), e a decisão está em `docs/USO-DE-IA.md` (D-006). A constituição não foi alterada: a §3 continua valendo, e a T2 é o que falta para cumpri-la.

## Rotas

| Rota | Método | Sucesso |
|---|---|---|
| `/pacientes` | `POST` | `201` |
| `/pacientes/{id}` | `GET` | `200` |
| `/salas` | `POST` | `201` |
| `/tipos-exame` | `POST` | `201` |
| `/agendamentos` | `POST` | `201` |
| `/agendamentos/{id}/status` | `PATCH` | `200` |
| `/agendamentos?data=2027-12-10&salaId=1&status=AGENDADO&page=0&size=20` | `GET` | `200` |

Exemplos (eles **gravam** no banco de desenvolvimento; para voltar à massa inicial antes dos testes, `docker compose down -v && docker compose up -d`):

```bash
curl -X POST localhost:8080/agendamentos -H 'Content-Type: application/json' \
  -d '{"pacienteId": 3, "salaId": 1, "tipoExameId": 1, "inicio": "2027-12-10T08:30:00"}'
curl -X PATCH localhost:8080/agendamentos/3/status -H 'Content-Type: application/json' \
  -d '{"status": "CANCELADO", "motivoCancelamento": "Paciente desistiu"}'
curl 'localhost:8080/agendamentos?data=2027-12-10&salaId=1'
```

Todo erro sai como `ProblemDetail` (RFC 9457), com título e mensagem em português:

| Categoria | HTTP | Exemplo |
|---|---|---|
| dados inválidos | `400` | CPF inválido, campo ausente, `status` fora da lista (com os valores aceitos) |
| não encontrado | `404` | paciente ou agendamento inexistente |
| conflito | `409` | CPF ou nome de sala repetido; horário ocupado; mudança simultânea |
| regra de negócio | `422` | sala inativa, agendar no passado, transição de status proibida, cancelar sem motivo |

## Decisões tomadas

Cada decisão está no `plan.md` da sua feature (`docs/specs/<feature>/plan.md`), com as alternativas descartadas. As principais:

- **Spring Boot 3.5.16 com JUnit 5**, e não Boot 4 (que traz JUnit 6): o PDF pede JUnit 5. Por isso, PostgreSQL 17 (`docs/USO-DE-IA.md`, D-001 e D-002).
- **Códigos HTTP** (o PDF não os fixa): 400, 404, 409 e 422, um por categoria de erro (plano 01, D2). O 422 separa "os dados estão certos, mas a operação não é permitida" de "dados inválidos".
- **Regras também no banco:** CPF único, nome de sala único (sem diferenciar maiúsculas), duração maior que zero, motivo obrigatório só no cancelamento e, principalmente, as constraints `EXCLUDE` que impedem sobreposição na mesma sala e para o mesmo paciente, ignorando cancelados (plano 00). A aplicação dá a mensagem clara; o banco garante a regra mesmo com duas requisições ao mesmo tempo.
- **Intervalo semiaberto `[início, fim)`:** encostar não conflita, como o PDF pede. O mesmo `[)` está na consulta e na constraint.
- **Ordem das validações:** dados inválidos → não encontrado → regra de negócio → conflito, para a resposta apontar sempre o primeiro problema (AG-11, ST-14).
- **Corrida entre requisições:** a constraint do banco recusa a segunda gravação e o erro vira `409`; um deadlock nessa corrida também vira `409`, nunca `500` (plano 03, D5).
- **Mudanças de status simultâneas:** `@Version` na coluna `versao`; a segunda mudança é recusada com `409` em vez de sobrescrever a primeira (plano 04, D4).
- **`PATCH` para o status**, porque altera só uma parte do agendamento (plano 04, D1). O PDF deixa o método a critério do candidato.
- **Datas sem fuso**, no horário da clínica (`America/Sao_Paulo`). Um `inicio` com `Z` ou offset é recusado com `400`, em vez de ser gravado 3 horas fora do pedido (plano 03, D8).
- **"Agora" vem de um `Clock` injetado**, para os testes serem determinísticos (constituição §7).
- **Mensagens:** seguem o PDF; "O paciente" em vez de "a paciente", porque a mensagem não deduz o gênero pelo nome (plano 03, D6).
- **Agenda do dia:** inclui cancelados quando não há filtro de status; ordem pelo início e, no empate, pelo id, para a paginação não repetir nem pular itens; `page` padrão 0 e `size` padrão 20, com `size` de 1 a 100; uma página além do limite do Hibernate responde `400`, não `500` (plano 05, D3 e D4). O formato da página segue o PDF (`conteudo`, `pagina`, `tamanho`, `totalElementos`, `totalPaginas`).

## O que faria com mais tempo

- **Controle de versão pelo cliente (`If-Match`/ETag):** hoje a trava otimista protege duas mudanças simultâneas, mas não um cliente que leu o agendamento há minutos (plano 04, R3). Para valer de verdade, o cabeçalho teria de ser obrigatório, e o cenário 9 do PDF não o envia.
- **Teste de estresse HTTP** com requisições simultâneas no mesmo horário: hoje a corrida é provada no banco e a tradução para `409`, no tratador de erros, separadamente.
- **Testes JUnit do schema** (T2 da feature 00), no lugar do `scripts/testar-banco.sh`, num banco de teste separado do de desenvolvimento.
- **Regras que o PDF não pede:** impedir `REALIZADO` antes do horário do exame; horário de funcionamento das salas; histórico de mudanças de status.
- **Mensagens com a data** quando um exame atravessa a meia-noite (hoje saem só com `HH:mm`).
- **Documentação OpenAPI/Swagger** e a **tela Angular** da agenda do dia (diferenciais do PDF).

## Uso de IA

<!-- Seção escrita pelo autor. -->

O registro detalhado (o que a IA sugeriu, o que eu decidi e por quê) está em [`docs/USO-DE-IA.md`](docs/USO-DE-IA.md).

## Como este projeto foi desenvolvido

Spec-Driven Development: para cada feature, primeiro a especificação (`spec.md`), depois o plano técnico (`plan.md`) e as tarefas (`tasks.md`), e só então o código, uma tarefa por commit. Os testes citam o ID do critério de aceite que cobrem. Veja `docs/specs/00-constituicao.md`.
