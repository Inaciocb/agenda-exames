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

Os testes do schema (pacote `schema`) usam os bancos `agenda_teste` e `agenda_teste_massa`, que o Docker cria na primeira vez que sobe o volume. Se os testes falharem com `database "agenda_teste" does not exist` (ou `agenda_teste_massa`), o volume é anterior a esses bancos: rode `docker compose down -v && docker compose up -d` uma vez (apaga o banco de desenvolvimento; o Flyway recria a massa inicial no próximo start).

### O que os testes cobrem

- **Regras de negócio:** cada critério de aceite das specs 01 a 05 tem teste com o ID no `@DisplayName` (ex.: `AG-03: ...`). Domínio com JUnit puro; services com Mockito e `Clock` fixo; controllers com `@WebMvcTest`, conferindo o status HTTP e o `ProblemDetail` de cada erro.
- **Banco real:** o `validate` do schema, as consultas, as constraints de exclusão, a trava otimista e a agenda do dia rodam contra o PostgreSQL (`@SpringBootTest`/`@DataJpaTest`). Os testes que gravam desfazem o que gravam e devolvem as sequências ao maior id.
- **Os testes de banco partem da massa inicial** e usam o banco de desenvolvimento, exceto os do pacote `schema`, que usam o `agenda_teste` e o `agenda_teste_massa` e os recriam pelas migrations. Se você cadastrou algo à mão (inclusive pelos exemplos de `curl` abaixo), recrie o banco antes de rodar os testes: `docker compose down -v && docker compose up -d`.
- **Enunciado:** `RotasDoEnunciadoTest` confere que as rotas expostas são exatamente as do PDF; `CenariosDoEnunciadoTest` roda os 12 cenários do JSON do PDF contra a aplicação inteira, cada um partindo da massa inicial. Se o banco não estiver só com a massa, ele para com uma mensagem dizendo isso.
- **CI:** o GitHub Actions roda `./mvnw test`, o `scripts/testar-banco.sh` e o `scripts/verificar-requisitos.sh` (requisitos técnicos do PDF que nenhum teste JUnit pega) em todo pull request.

### Exceção registrada: testes do banco fora do JUnit, por enquanto

A constituição (`docs/specs/00-constituicao.md`, §3) pede testes de integração com o PostgreSQL de verdade, em JUnit, para o que só o banco garante: as constraints, a concorrência (AG-12) e as migrations. **Hoje essa exigência da §3 só está cumprida em parte.** Por causa do prazo de entrega, os testes JUnit do schema (plano 00, decisão D7) foram adiados para depois do obrigatório. Eles são a tarefa T2 da feature 00.

Até lá, o `scripts/testar-banco.sh` cobre o que os testes JUnit ainda não cobrem. Ele cria um banco separado (`agenda_teste_script`), aplica as migrations e roda 36 casos, entre eles:
- a recusa de cada constraint nomeada (CHECK, UNIQUE e EXCLUDE); as restrições NOT NULL não têm caso próprio;
- duas gravações simultâneas com horários sobrepostos na mesma sala, das quais só uma pode ser aceita;
- a massa inicial comparada campo a campo com o JSON do enunciado.

O que essa exceção custa:
- O script roda fora do `./mvnw test` (à mão ou na CI, em todo pull request) e não usa `@DisplayName` com o ID do critério.
- O script aplica as migrations com `psql`, não pelo Flyway. Quem passa as migrations pelo Flyway é o `./mvnw test`: o `MigrationsTest` apaga o `agenda_teste` e aplica a V1 e a V2 do zero a cada execução.
- Alguns critérios do modelo de dados ainda não têm verificação nenhuma: MD-05 e SEED-04. (MD-02, MD-06 e MD-07 já têm teste JUnit: `AgendaExamesApplicationTests`, `MudancaDeStatusBancoTest` e `MigrationsTest`.)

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

## O projeto e os testes, hoje

O projeto é uma API REST para a agenda de exames de uma clínica de diagnóstico por imagem. Ela cadastra pacientes, salas e tipos de exame; agenda exames sem deixar dois exames se sobreporem na mesma sala ou para o mesmo paciente; controla o status de cada agendamento (agendado, confirmado, realizado, cancelado), com as trocas permitidas e o motivo obrigatório no cancelamento; e mostra a agenda do dia, com filtros e paginação. A parte obrigatória do enunciado está completa; os diferenciais (Swagger/OpenAPI, a tela Angular e os testes JUnit do schema) ainda não foram feitos.

Resultado da última execução completa, com o banco no ar e partindo da massa inicial:

| Verificação | Comando | Resultado |
|---|---|---|
| Testes JUnit (domínio, services, controllers, banco real, rotas e os 12 cenários do PDF) | `cd backend && ./mvnw test` | 308 testes, 0 falhas, 0 erros |
| Regras garantidas pelo banco (constraints e corrida entre duas gravações) | `./scripts/testar-banco.sh` | 36 casos, 0 falhas |
| Requisitos técnicos do PDF e seções do README | `./scripts/verificar-requisitos.sh` | 23 ok, 0 falhas, 0 avisos |

Os três rodam na CI em todo pull request. O que cada grupo de testes cobre está em [O que os testes cobrem](#o-que-os-testes-cobrem).

## Uso de IA

- Primeiramente, antes de arranjar o framework de desenvolvimento com agentes de IA, eu defini quais seriam as versões das stacks especificadas na descrição da tarefa. A discussão foi com o Claude, ponderando compatibilidades entre as stacks exigidas, evitar últimas versões para focar em compatibilidade, etc. Chegamos na conclusão da combinação mencionada no topo do README. Exemplo: **D-001:** o motivo do Boot 3.5.16 foi o PDF exigir JUnit 5, e o Boot 4 traz JUnit 6. Além disso, **a IA sugeriu o Boot 4.1 e eu decidi contra, porque queria usar o Junit 5 que o pdf pedia.**

- Após isso, **decidi usar o SDD**, mencionado na primeira etapa da entrevista técnica como a boa prática de uso de IA na Animati. Focando na “accountability” onde o programador responsável responde por cada linha entregue, independente de quem tenha escrito. Levei a sério os princípios do SDD que estão se tornando consolidados na era de agentes de IA.

- Specs como fonte de verdade, elaborar uma constituição, quebrar as specs em tarefas.

O esquema ficou assim:

<img src="docs/img/uso-de-ia/1-esquema-sdd.png" alt="Esquema do SDD: antes do código, montar a equipe de IA e construir uma feature por vez" width="560">

Com esse arranjo, a partir da descrição do desafio, é feita uma constituição e as specs, depois os planos e a quebra deles em tarefas, as tarefas são os commits.

Com os arquivos para o SDD montado, decidi 100% sozinho qual esquema de agentes e quais poderes eles teriam, não quis delegar essa tarefa exclusivamente à IA. Um diagrama feito pelo claude mostra como o fluxo de trabalho funcionou:

<img src="docs/img/uso-de-ia/2-fluxo-de-trabalho.png" alt="Fluxo de trabalho: programador, revisor, hook do Git e professor, com o autor no meio do ciclo" width="640">

Nenhum agente commita ou faz merge, eles me ajudam a gerar boas mensagens de commit com base no git flow.

O revisor é instruido a tentar encontrar defeitos, o que acontecia em mais ou menos 1/3 dos casos. Ele não podia elogiar (não precisava perder tempo/tokens com isso).

Para que eu atendesse ao requisito de “saber explicar o código” da ementa do desafio, eu criei um terceiro agente que ficava esperando o hook de um commit acontecer e ele gerava uma “aula/relatório” do código todo para que eu sempre possa estar a par da evolução da codebase, mesmo que o revisor já tenha aprovado e vários testes tenham rodado. Outra vantagem disso é poder voltar no tempo com facilidade e ler o que um commit faz, o que facilita muito “se encontrar” nos momentos do código. Além disso, tem um relatório/aulas do esquema inteiro do projeto.

<img src="docs/img/uso-de-ia/3-pasta-das-aulas.png" alt="Pasta das aulas: 1-visao-geral-e-temas, 2-aulas-dos-commits e INDICE.md" width="380">

Aqui ficou a disposição das permissões dos agentes:

<img src="docs/img/uso-de-ia/4-permissoes-dos-agentes.png" alt="Tabela de permissões do programador, do revisor, do professor e do autor" width="760">

O uso de IA foi este, para produzir codigo e manter o projeto no escopo do pedido, garantindo as regras de negócio.

O registro detalhado (o que a IA sugeriu, o que eu decidi e por quê) está em [`docs/USO-DE-IA.md`](docs/USO-DE-IA.md).

## Como este projeto foi desenvolvido

Spec-Driven Development: para cada feature, primeiro a especificação (`spec.md`), depois o plano técnico (`plan.md`) e as tarefas (`tasks.md`), e só então o código, uma tarefa por commit. Os testes citam o ID do critério de aceite que cobrem. Veja `docs/specs/00-constituicao.md`.
