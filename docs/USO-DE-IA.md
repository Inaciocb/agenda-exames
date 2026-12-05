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

## Correções feitas nas sugestões da IA

- (preencher ao longo do projeto)
