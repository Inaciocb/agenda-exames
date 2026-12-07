# Tarefas 00: Modelo de dados

Spec: [`spec.md`](spec.md). Plano: [`plan.md`](plan.md).

Versão curta, por prazo de entrega (plano, R13; `docs/USO-DE-IA.md`, D-006). Os testes JUnit do schema (D7) ficam adiados para depois do obrigatório, como diferencial; até lá, a verificação do banco é o `scripts/testar-banco.sh`. **Atualização (06/12/2026):** a T2 foi concluída; o script saiu na T2.5, e o banco é verificado pelos testes do pacote `schema`.

- [x] **T1 - Migrations V1 e V2, configuração do Flyway e script de verificação**
  - **Critérios implementados:** MD-01, MD-02, MD-03, MD-04 (inclusive AG-12), MD-05, MD-06 (coluna), MD-07 (índice), MD-08/SEED-01 a SEED-03.
  - **Critérios verificados nesta tarefa:** só parte deles. O que cada um tem (ou não tem) de verificação está na R13 do plano. Em resumo: MD-02, MD-05, MD-06, MD-07 e SEED-04 ainda não têm verificação.
  - **Arquivos:**
    - `backend/src/main/resources/db/migration/V1__criar_tabelas.sql` (com `ck_sala_nome_sem_espacos`, D9);
    - `backend/src/main/resources/db/seed/V2__dados_iniciais.sql`;
    - `backend/src/main/resources/application.yml` (`ddl-auto: validate`, `open-in-view: false`, `flyway.locations` com `db/migration` e `db/seed`);
    - `scripts/testar-banco.sh` (MD-03, MD-04, D9 e SEED-01 a SEED-03; ver R13).
  - **Como verificar:** `docker compose down -v && docker compose up -d`; `./scripts/testar-banco.sh` termina com 0 falhas; `cd backend && ./mvnw test` verde logo depois do `down -v` (o contexto sobe e o Flyway aplica V1 e V2 no banco vazio; sem entidades, o `validate` ainda não confere nenhuma coluna).
  - **Commit:** `feat: migrations do modelo de dados e massa inicial`

- [x] **T2 - (Adiada) Testes JUnit do schema, conforme a D7**
  - **Critérios:** MD-01 a MD-08, com `@DisplayName` por ID; inclui o que hoje não tem verificação nenhuma: MD-02 (via `information_schema`), MD-05, MD-06, MD-07 e SEED-04.
  - **Arquivos:** os da D7 (script de criação dos bancos de teste, `docker-compose.yml`, `application-test.yml`, `BancoDeTesteConfig` e as classes de teste em `br.com.desafio.agendaexames.schema`). Ao terminar, apagar o `scripts/testar-banco.sh` e atualizar o README.
  - **Como verificar:** `./mvnw test` verde duas vezes seguidas; cada caso do script tem um teste equivalente.
  - **Quando:** só se houver tempo, depois do obrigatório inteiro, ou seja, depois do PR da 05, que termina com o README obrigatório. É o primeiro diferencial, na branch `feat/00-testes-schema`, e vem antes do ajuste final do README (ordem final no CLAUDE.md). Antes de começar, quebrar em tarefas menores, seguindo as subseções D7.1 a D7.4 do plano.
  - **Impacto na CI:** ao apagar o `scripts/testar-banco.sh`, ajustar o job `testes` do `.github/workflows/ci.yml` (risco CR5 de `docs/ci/plan.md`).
  - **Commit:** um por tarefa, a definir.
  - **Quebra (06/12/2026, branch `feat/00-testes-schema`; ajustes A1 a A5 do plano):**
    - [x] **T2.1 - Bancos de teste e testes das migrations** (D7.1 a D7.3; A1 a A4)
      - `docker/postgres/init/01-bancos-de-teste.sql` + montagem no `docker-compose.yml`; `src/test/resources/application-test.yml`; `schema/BancoDeTesteConfig` (`clean` + `migrate`); passo no `ci.yml` que cria os bancos com o mesmo SQL.
      - Testes: `MD-01`, `MD-06` (coluna), `MD-07` (índice).
      - Verificar: `docker compose down -v && docker compose up -d`; `./mvnw test` verde duas vezes seguidas.
      - Commit: `test: banco de teste separado e testes das migrations (MD-01, MD-06, MD-07)`
    - [x] **T2.2 - Constraints CHECK e UNIQUE (MD-03)**
      - Um `@Test` por caso de cada constraint `ck_`/`uk_` da rastreabilidade (uma violação por transação; ajuste A7), conferindo o nome da constraint.
      - Commit: `test: constraints CHECK e UNIQUE do schema (MD-03)`
    - [x] **T2.3 - Constraints de exclusão, corrida e fim gravado (MD-04, MD-05)**
      - AG-02 a AG-06, ST-13 em SQL puro; AG-12 com duas conexões, a B numa thread separada e espera com limite (A8); MD-05.
      - Commit: `test: constraints de exclusão, corrida entre gravações e fim gravado (MD-04, MD-05)`
    - [x] **T2.4 - Massa inicial e banco sem massa (SEED-01 a SEED-04)**
      - SEED-01 campo a campo contra o PDF; SEED-02 próximos ids; SEED-04 sem a pasta `db/seed`. Os três em `agenda_teste_massa`, recriado a cada teste pela API do Flyway (D7.4, A9).
      - Commit: `test: massa inicial e banco sem massa (SEED-01 a SEED-04)`
    - [x] **T2.5 - Troca do script pelos testes JUnit**
      - Apagar `scripts/testar-banco.sh`; tirar os passos dele do `ci.yml`; atualizar a coluna "Teste" da rastreabilidade do plano (A7); atualizar README (rodar os testes, "Exceção registrada", tabela de resultados, "com mais tempo"), `CLAUDE.md` (comandos), R13 deste plano e CR5 de `docs/ci/plan.md`.
      - Verificar: cada caso do script tem teste equivalente (tabela no PR); `./scripts/verificar-requisitos.sh` com `README_ESTRITO=1` verde.
      - Commit: `chore: testes JUnit do schema no lugar do testar-banco.sh`
