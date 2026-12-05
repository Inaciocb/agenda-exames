# Uso de IA neste projeto

O enunciado permite IA e pede que o uso seja contado. Este arquivo é atualizado ao longo do trabalho.

## Ferramenta

Claude (Anthropic), usado como par de programação.

## Como foi usado

| Etapa | O que a IA fez | O que eu fiz |
|---|---|---|
| Leitura do enunciado | Levantou armadilhas das regras (intervalo meio-aberto, cancelados, concorrência, "agora" testável) | Validei cada ponto contra o PDF |
| Ambiente | Sugeriu PostgreSQL 18 em vez do 19, porta 5433, `ddl-auto=validate` | Escolhi versões, gerei o projeto no Spring Initializr, subi e testei localmente |
| Versões | Apontou que o Spring Boot 4 traz JUnit 6 (o PDF pede JUnit 5) e recomendou Boot 4.1 | **Mudei a recomendação**: escolhi Boot 3.5.16 + JUnit 5 para seguir o PDF à risca. Em consequência, troquei o PostgreSQL 18 pelo 17 (ver Decisões) |
| Specs | Rascunhou constituição e specs a partir do PDF, com critérios numerados | Revisei, ajustei e aprovei cada critério e cada decisão marcada como **[Decisão]** |
| Modelo de dados (Spec 00) | Rascunhou no chat a `V1__criar_tabelas.sql`, a `V2__dados_iniciais.sql` e o `scripts/testar-banco.sh` **antes do plano**, invertendo o fluxo SDD | Pedi o `plan.md` tratando esses arquivos como implementação candidata; o plano conferiu cada critério contra eles, apontou as divergências e eu decidi cada uma (ver D-005) |

## Regras que segui

- A IA trabalha a partir de spec, plano e tarefa aprovados por mim, nunca de um prompt solto.
- Revisei todo diff contra os critérios de aceite antes de cada commit.
- Nenhum código entra sem que eu saiba explicar cada linha; quando não sabia, pedi explicação e reescrevi até entender.
- Correções que fiz nas sugestões da IA ficam registradas abaixo.

## Decisões

### D-001: Spring Boot 3.5.16 + JUnit 5 (e não Boot 4)
- **Contexto:** o PDF aceita Spring Boot 3 ou 4 e exige JUnit 5. O Spring Boot 4 traz JUnit 6.
- **Sugestão da IA:** Boot 4.1 (versão com suporte gratuito), registrando a diferença do JUnit.
- **O que decidi:** Boot 3.5.16 com JUnit 5, porque o requisito do PDF é explícito e entendo que "Boot 3 + JUnit 5" é a combinação que eles tinham em mente.
- **Por que 3.5.16:** é a última versão de correção (patch) da linha 3.5 e reúne todas as correções de bugs e de segurança publicadas.
- **Custo aceito:** a linha 3.5 não recebe mais correções gratuitas desde 30/06/2026. Para um desafio técnico isso é aceitável; em produção eu migraria para o Boot 4.

### D-002: PostgreSQL 17 (e não 18)
- **Contexto:** o Spring Boot 3.5.16 traz o Flyway 11.7.2, de antes do lançamento do PostgreSQL 18.
- **O que decidi:** usar PostgreSQL 17 para manter a stack coerente (versões da mesma época, testadas juntas) e evitar avisos de "versão não testada" do Flyway.

### D-004: Usar Lombok e MapStruct
- **Contexto:** o PDF lista os dois como opcionais.
- **Sugestão da IA:** não usar nenhum dos dois (código explícito, mais fácil de explicar).
- **O que decidi:** usar os dois, porque são padrão em projetos Java maiores e quero que o projeto reflita como eu trabalharia num time.
- **Cuidados combinados:** nada de `@Data` em entidade JPA; DTOs continuam `record`; o MapStruct (não gerenciado pelo Spring Boot) foi fixado na 1.6.3, a última versão estável; o processador de anotações do Lombok roda antes do MapStruct (`lombok-mapstruct-binding`).

### D-005: Fluxo invertido no modelo de dados
- **Contexto:** a V1, a V2 e o `scripts/testar-banco.sh` foram rascunhados no chat antes do `plan.md`, o contrário do fluxo SDD (spec → plano → tarefas → código).
- **O que decidi:** não descartar os rascunhos, mas tratá-los como implementação candidata e fazer o plano revisá-los critério a critério. As divergências viraram decisões no plano (D6, D7, D9) e nada é commitado antes do `/revisar`.
- **Testes do banco:** JUnit 5 contra o PostgreSQL do docker compose, num banco `agenda_teste`, porque o PDF pede "teste de integração com o PostgreSQL local". Testcontainers foi considerado e descartado para não acrescentar dependência. O script bash sai quando os testes JUnit cobrirem os mesmos casos.

### D-006: Testes JUnit do schema adiados por prazo
- **Contexto:** o plano do modelo de dados (D7) previa testes de integração em JUnit 5 contra o PostgreSQL local, com bancos de teste próprios, `clean` + `migrate` e um teste de concorrência. Com o prazo de entrega no domingo, isso consumiria tempo que falta para as features com API.
- **Sugestão da IA:** o desenho completo da D7, em nove tarefas, duas delas escritas por mim.
- **O que decidi:** adiar os testes JUnit do schema para o fim do projeto, como diferencial (ordem revista na D-009: depois do obrigatório, antes do ajuste final do README). Até lá, o banco é verificado pelo `scripts/testar-banco.sh` (36 casos, inclusive concorrência), que passa a ser commitado. A D7 continua no plano como o desenho aprovado.
- **Custo aceito:** a verificação do banco fica fora do `./mvnw test` e depende de rodar o script; MD-02, MD-05, MD-06, MD-07 e SEED-04 ficam sem verificação nenhuma até lá (plano, R13). A MD-02 só passa a ser conferida quando as entidades existirem, porque sem elas o `validate` do Hibernate não tem o que comparar.
- **Onde a exceção fica registrada:** o revisor apontou que o adiamento contraria a §3 da constituição e sugeriu duas saídas: registrar a exceção na constituição ou explicá-la no README. Escolhi o README (seção "Rodar os testes"), sem alterar a constituição.

### D-007: Limite de tamanho dos textos e opcionais em branco (plano 01 + 02, D7 e D8)
- **Contexto:** a V1 limita as colunas de texto (nome e e-mail com 150 caracteres, telefone com 20), mas as specs 01 e 02 não falavam disso. Além disso, o `@Email` aceita string vazia.
- **Sugestão da IA:**
  - validar no DTO os mesmos limites do banco (`@Size`), com critérios novos nas specs: PAC-13, SAL-07 e TEX-04;
  - gravar como `null` o telefone e o e-mail enviados em branco.
- **O que decidi:** aprovei as duas sugestões e as specs 01 e 02 foram atualizadas.
- **Por quê:** sem o limite, um texto longo chegaria ao banco e viraria erro interno, e não uma resposta clara. Sem a conversão para `null`, um e-mail vazio voltaria como `""`, e não como `null`.

### D-008: CI no GitHub Actions e verificação dos requisitos do enunciado
- **Contexto:** os testes e o `scripts/testar-banco.sh` só rodavam quando alguém lembrava de rodá-los, e algumas regras não são conferidas por nenhum teste JUnit: requisitos técnicos do PDF (`ddl-auto`, Flyway, dependências, seções do README) e a stack fixada pela constituição §12 (Java 21, Spring Boot 3.5.16, PostgreSQL 17, portanto sem H2). O PDF aceita Java 17, 21 ou 25 e Spring Boot 3 ou 4: as versões exatas são escolha do projeto dentro disso, e não exigência do PDF (conferido por mim no PDF).
- **O que pedi:** um workflow com dois jobs em paralelo (testes contra um PostgreSQL igual ao do `docker-compose.yml`; conferência dos requisitos) e um script que confere esses requisitos item por item.
- **Sugestão da IA:** acrescentar à minha lista itens que o PDF pede e que faltavam: `generate-ddl`, Flyway não desligado, Mockito não excluído, Maven Wrapper, datasource PostgreSQL e a seção "o que faria com mais tempo" do README.
- **O que decidi:** aprovei o plano (`docs/ci/plan.md`) com um limite de 45 minutos para a CI ficar verde. As seções do README que faltam são aviso, e não falha, até a tarefa "README obrigatório" da feature 05, que liga `README_ESTRITO=1` (ordem final na D-009).
- **Escopo:** a CI não tem spec própria, porque é infraestrutura, sem regra de negócio; o `docs/ci/plan.md` basta como justificativa.
- **Achado investigado:** o aviso de HTTP 401 do repositório `flyway-community-db-support` vem do pom pai do Flyway 11.7.2, que o Spring Boot gerencia, e não do nosso `pom.xml`. É só aviso (risco CR1 do plano da CI).

### D-009: Ordem final do projeto (obrigatório, diferenciais e README)
- **Contexto:** faltava decidir em que ordem entram as últimas tarefas: os testes de rotas e dos cenários do PDF, a T2 da 00 (testes JUnit do schema, adiada na D-006) e o README final.
- **O que decidi primeiro:** tarefas da 05 → `RotasDoEnunciadoTest` e `CenariosDoEnunciadoTest` → T2 da 00 → README final, por último.
- **O que a revisão apontou:** o PDF só admite os diferenciais "depois que o obrigatório estiver pronto", e o README (decisões, o que faria com mais tempo, uso de IA) é obrigatório. Com a T2, que é diferencial, antes do README, o prazo podia acabar com o README incompleto.
- **Sugestão da IA:** dividir o README em duas partes e usar uma branch por bloco.
- **O que decidi no fim:**
  - **Ordem:**
    1. tarefas da 05;
    2. `RotasDoEnunciadoTest` e `CenariosDoEnunciadoTest`;
    3. README obrigatório, com `README_ESTRITO=1`, como última tarefa da 05 e do obrigatório;
    4. diferenciais, só se houver tempo: T2 da 00, Swagger e Angular;
    5. ajuste final do README, por último.
  - **Branches:** o PR da 05 sai depois do README obrigatório. A T2 vai para `feat/00-testes-schema` e o ajuste final para `docs/readme-final`, cada um com o seu PR.
- **Por quê:** a entrega fica completa segundo o PDF mesmo que não sobre tempo para nenhum diferencial.

## Correções feitas nas sugestões da IA

- **Nome de sala com espaços nas pontas (Spec 00, SAL-06):** o rascunho da V1 tinha o índice único da sala só em `lower(nome)`, então o banco aceitaria " Sala RX 1" ao lado de "Sala RX 1". A revisão no Claude Code apontou a falha. Correção: acrescentei `CHECK (nome = btrim(nome))` na tabela `sala`, mantendo o índice em `lower(nome)`. Assim o banco exige o nome já sem espaços; se a aplicação esquecer de removê-los, a gravação é recusada em vez de criar uma duplicata em silêncio.
