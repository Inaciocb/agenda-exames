# Plano da CI

Aprovado pelo autor em 05/12/2026, com limite de 45 minutos para a CI ficar verde. Se não ficar, as features seguem e a CI volta no domingo.

## Objetivo
Conferir em todo `push` na `main` e em todo pull request:
- os testes JUnit;
- os requisitos técnicos do PDF que nenhum teste JUnit pega (`scripts/verificar-requisitos.sh`).

## Componentes

| Componente | O que faz |
|---|---|
| `.github/workflows/ci.yml` | Dois jobs em paralelo: `testes` e `requisitos-do-enunciado` |
| Job `testes` | Serviço `postgres:17-alpine` igual ao do `docker-compose.yml`: banco `agenda_exames`, usuário e senha `agenda`, `TZ=America/Sao_Paulo`, porta `5433`, healthcheck `pg_isready`. Java 21 Temurin com cache do Maven. Cria os bancos de teste com `psql -f docker/postgres/init/01-bancos-de-teste.sql` e roda `./mvnw -B test` em `backend/` (as regras do banco estão nos testes do pacote `schema`; o antigo `scripts/testar-banco.sh` foi apagado na T2.5 da feature 00). Se algum passo falhar, publica `backend/target/surefire-reports` como artefato |
| Job `requisitos-do-enunciado` | Roda `./scripts/verificar-requisitos.sh` |
| `scripts/verificar-requisitos.sh` | Confere os requisitos técnicos do PDF item a item (✅/❌/⚠️). Sai com código 1 se algum falhar |

## Decisões
- **C1. Versões das actions:** `actions/checkout@v7`, `actions/setup-java@v6` e `actions/upload-artifact@v7`. São tags da versão principal, que recebem as correções da mesma versão. As últimas releases, conferidas com `gh api` em 05/12/2026, eram checkout v7.0.1, setup-java v6.3.0 e upload-artifact v7.0.2.
- **C1b. `timeout-minutes`:** 20 no job `testes` e 5 no `requisitos-do-enunciado`, para um travamento não ocupar o runner pelas 6 horas do padrão do GitHub.
- **C2. `permissions: contents: read`:** os jobs só leem o repositório.
- **C3. Itens do `verificar-requisitos.sh`**, conferidos contra o PDF:
  - `ddl-auto` só `validate`, com ou sem aspas. As chaves equivalentes (`hibernate.hbm2ddl.auto`, `jakarta.persistence.schema-generation.database.action`) só podem ter `validate` ou `none`. Valem os `application*` e as propriedades escritas no código Java dos testes (`@SpringBootTest(properties = ...)`, `@TestPropertySource`);
  - sem `spring.jpa.generate-ddl: true`;
  - migrations `V<n>__*.sql` em `db/migration`;
  - Flyway não desligado;
  - Java 21 e Spring Boot 3.5.16 (o PDF aceita Java 17, 21 ou 25 e Spring Boot 3 ou 4; Java 21 e Boot 3.5.16 são escolhas da constituição §12, `docs/specs/00-constituicao.md`, dentro do que o PDF permite; o script diz isso na saída);
  - dependências web, data-jpa, validation, flyway (core e postgresql), driver postgresql e starter-test;
  - o starter-test não exclui o Mockito;
  - Maven Wrapper presente;
  - sem H2 (decorre da constituição §12: o banco é o PostgreSQL 17);
  - datasource PostgreSQL;
  - seções do README: subir o banco, rodar a aplicação, rodar os testes, decisões, o que faria com mais tempo e uso de IA. Só contam títulos fora dos blocos de código, onde `# sobe o banco` é comentário de shell.

  O pom.xml é lido sem os comentários XML: dependência comentada não conta.

  O script **não** confere o que outros mecanismos já cobrem: camadas, tratamento de erros e testes unitários (revisor e testes); rotas exatas (`RotasDoEnunciadoTest`, feature 05).
- **C4. README como aviso:** com `README_ESTRITO=0` (o padrão), seção do README que falta aparece como ⚠️ e não derruba o build. Isso vale até a tarefa "README obrigatório", a última da feature 05 e do obrigatório, que escreve essas seções e liga `README_ESTRITO=1` na CI (`docs/specs/05-agenda-do-dia/tasks.md`).
- **C5. Branch própria:** a CI é desenvolvida na `chore/ci`, a partir do `main`, e entra por pull request.

## Riscos
- **CR1. Aviso `flyway-community-db-support` (HTTP 401) na saída do Maven.** Foi observado com o `~/.m2` local já populado; no runner o cache começa vazio, e o primeiro PR confirma se continua sendo só aviso.
  - **De onde vem:** do `flyway-parent-11.7.2.pom`, o pom pai do Flyway gerenciado pelo Spring Boot 3.5.16. Ele declara o repositório `https://maven.pkg.github.com/flyway/flyway-community-db-support`. O nosso `pom.xml` não declara repositório nenhum.
  - **Por que dá 401:** o GitHub Packages exige autenticação até para leitura. O Maven recebe 401 ao buscar metadados ali e segue, porque todas as dependências vêm do Maven Central.
  - **Efeito:** é só aviso, vindo de uma dependência transitiva. Não afeta o build e deve aparecer igual na CI.
- **CR2. O workflow só pode ser testado no GitHub.** Antes do push, o `verificar-requisitos.sh` roda localmente. O primeiro pull request é o teste real.
- **CR3. Cliente `psql` no runner.** O `ubuntu-latest` traz o cliente do PostgreSQL. Por garantia, o job instala o `postgresql-client` se o `psql` não existir.
- **CR4. Estado do banco.** Na CI o banco nasce vazio a cada execução e o Flyway aplica V1 e V2. Então os testes que leem a massa inicial (`SalaRepositoryTest`, futuros cenários do PDF) partem sempre do estado esperado. Ver também a R7 do plano 01.
- **CR5. Acoplamento com a T2 da feature 00.** A T2 (testes JUnit do schema, adiada para o fim) prevê apagar o `scripts/testar-banco.sh` e criar bancos de teste por script de inicialização. O serviço do GitHub Actions sobe antes do checkout e não monta arquivos do repositório. Quando a T2 for feita, o job `testes` precisa ser ajustado: tirar o passo do script e criar os bancos de teste num passo com `psql`. **Resolvido na T2:** o passo "Criar os bancos de teste" roda o mesmo arquivo SQL do Docker (plano 00, A3), e o passo do script saiu na T2.5.
- **CR6. Concorrência no `testar-banco.sh` (AG-12).** O caso usa `sleep 0.5` para a sessão A gravar antes da B. Num runner carregado, a ordem pode se inverter e a CI ficar vermelha de vez em quando. Se acontecer, trocar o `sleep` por uma espera ativa (conferir o lock em `pg_locks`). **Deixa de valer com a T2.5:** o script saiu; o AG-12 agora é o `CorridaEntreGravacoesTest`, que confere que a B ainda espera antes de a A confirmar e, numa máquina lenta, passa sem concorrência de verdade, mas nunca fica vermelho por engano (plano 00, A8).
- **CR7. Lacunas conhecidas do script.** Nenhum destes formatos existe no projeto:
  - **Flyway, falso negativo:** YAML com chave pontuada (`spring.flyway:`) e a forma em fluxo (`flyway: {enabled: false}`). O job `testes` quebraria mesmo assim, porque sem migrations o `validate` falha.
  - **Flyway, falso positivo:** o actuator em YAML (`management:` / `endpoint:` / `flyway:` / `enabled: false`) é marcado como Flyway desligado. A forma em properties (`management.endpoint.flyway.enabled`) já fica de fora.
  - **`ddl-auto`, falso negativo:**
    - relaxed binding (`ddlAuto`, variável de ambiente `SPRING_JPA_HIBERNATE_DDL_AUTO`);
    - `hbm2ddl` aninhado em YAML (`hibernate:` / `hbm2ddl:` / `auto: create`);
    - `@DynamicPropertySource` (`registry.add("...ddl-auto", () -> "create")`), porque o script só lê o formato `chave=valor` no código Java.
