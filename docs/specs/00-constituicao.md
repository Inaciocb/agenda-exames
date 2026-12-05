# Constituição do projeto

Princípios que valem para todas as features. Specs, planos, tarefas e código, inclusive o gerado com IA, precisam respeitá-los. Se um princípio precisar mudar, a mudança é feita aqui primeiro, em commit próprio.

## 1. A spec é a fonte de verdade
Comportamento novo ou alterado começa na `spec.md` da feature. Código que não atende a um critério, ou que faz algo que nenhum critério pede, está errado, mesmo que funcione.

## 2. Fluxo de cada feature
`spec.md` (o quê e por quê) → `plan.md` (como: decisões técnicas e motivo) → `tasks.md` (passos pequenos e testáveis) → implementação, uma tarefa por commit.

## 3. Toda regra de negócio tem teste
- **Testes unitários** com JUnit 5 + Mockito para cada critério de regra de negócio.
- **Testes de integração** com o PostgreSQL de verdade para o que só o banco garante: as constraints (§8), a concorrência (AG-12) e as migrations.
- O teste cita o ID do critério que cobre, por exemplo `@DisplayName("AG-03: exame que começa quando outro termina não conflita")`.

## 4. Schema só pelo Flyway
`spring.jpa.hibernate.ddl-auto=validate`. Migration já aplicada nunca é editada: correção é uma nova migration.
A estrutura do banco (tabelas, constraints) e a massa de dados fictícios ficam em migrations separadas (Spec 06).

## 5. Camadas com responsabilidade única
- **Controller**: traduz HTTP ↔ DTO. Não tem regra de negócio e nunca expõe entidade JPA.
- **Service**: orquestra o caso de uso, define a transação e aplica regras que dependem do banco (conflitos, unicidade).
- **Domínio**: entidades e enums com regras puras (transição de status, cálculo do fim, validação de CPF).
- **Repository**: só acesso a dados.

## 6. Erros previsíveis e claros
Toda falha retorna `ProblemDetail` (RFC 9457) com uma mensagem em português que diz o que deu errado. Erro causado pelo cliente nunca vira 500.

## 7. Tempo é injetado
Nenhuma chamada a `LocalDateTime.now()` sem `Clock`. O "agora" vem de um `Clock` configurado no fuso da clínica (`America/Sao_Paulo`), o que deixa os testes determinísticos.

## 8. Integridade também no banco
O que puder ser garantido por constraint (NOT NULL, UNIQUE, CHECK, EXCLUDE) é garantido no banco, além da validação na aplicação. A aplicação dá a mensagem clara; o banco garante a regra mesmo sob concorrência.

## 9. Ferramentas padrão de mercado, usadas com critério
Nenhuma dependência sem motivo registrado. Lombok e MapStruct são usados porque são padrão em projetos Java maiores:
- **Lombok** nas entidades, só com anotações explícitas (`@Getter`, `@NoArgsConstructor(access = PROTECTED)`...). **Nunca `@Data` em entidade JPA**: o `equals`, o `hashCode` e o `toString` gerados percorrem os relacionamentos e causam consultas extras ou laços infinitos.
- **DTOs continuam sendo `record`**: o Java já resolve ali o que o Lombok faria.
- **MapStruct** para converter entidade ↔ DTO; o código gerado fica em `target/generated-sources` e pode ser lido.

## 10. Commits pequenos e com significado
Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `chore:`, `refactor:`), um por tarefa. A mensagem diz o que mudou e, quando não for óbvio, por quê.

## 11. Uso de IA
A IA implementa a partir de spec, plano e tarefa aprovados. Todo diff é revisado contra os critérios antes do commit. O uso fica registrado em `docs/USO-DE-IA.md`.

## 12. Stack obrigatória
Versões escolhidas e justificadas em `docs/USO-DE-IA.md`. Não mudam sem nova decisão registrada.

| Item | Versão |
|---|---|
| Java | 21 |
| Spring Boot (Web, Data JPA, Validation) | 3.5.16 |
| Build | Maven, via Maven Wrapper (`./mvnw`) |
| Banco | PostgreSQL 17 (Docker) |
| Schema | Flyway (gerenciado pelo Spring Boot) |
| Testes | JUnit 5 + Mockito (gerenciados pelo Spring Boot) |
| Opcionais adotados | Lombok (gerenciado pelo Spring Boot), MapStruct 1.6.3 |

## 13. Entrega
- Repositório Git público, com commits ao longo do trabalho.
- O README precisa ter: como subir o banco e rodar a aplicação; como rodar os testes; as decisões tomadas e o que seria feito com mais tempo; e como a IA foi usada.

## Convenções gerais da API
- Datas e horas em ISO-8601 sem fuso (`2027-12-10T08:00:00`), interpretadas no horário local da clínica (`America/Sao_Paulo`).
- Categorias de erro usadas nas specs (os códigos HTTP são definidos nos planos):
  - **dados inválidos**: requisição malformada ou campo que não passa na validação;
  - **não encontrado**: o recurso pedido não existe;
  - **conflito**: colide com algo que já existe (CPF ou nome repetido, horário ocupado);
  - **regra de negócio**: os dados são válidos, mas a operação não é permitida (sala inativa, transição de status proibida).
