# Plano 01 + 02: Pacientes, salas e tipos de exame

Specs: [`01-pacientes/spec.md`](spec.md) e [`02-salas-tipos-exame/spec.md`](../02-salas-tipos-exame/spec.md). As duas features são planejadas juntas: têm o mesmo formato (cadastro simples) e dividem a infraestrutura comum que nasce aqui. Depende de: constituição (§3, §5, §6, §7, §8, §9), plano 00 (V1, D3, D8).

Primeira feature com API. Por isso, ela também cria o que as specs 03 a 05 vão reaproveitar: o tratamento de erros, os códigos HTTP de cada categoria e o `Clock`.

## Componentes

Pacote base `br.com.desafio.agendaexames`, organizado **por feature** (D1).

| Componente | Camada | Critérios |
|---|---|---|
| `comum.ClockConfig`: bean `Clock` em `America/Sao_Paulo` | Infra | §7, PAC-09 |
| `comum.erro.DadosInvalidosException`, `NaoEncontradoException`, `ConflitoException` | Domínio (exceções) | D3 |
| `comum.erro.TratadorDeErros` (`@RestControllerAdvice`, estende `ResponseEntityExceptionHandler`) | Controller | D2, D3, D4 |
| `application.yml`: `spring.jackson.deserialization.accept-float-as-int: false` (D6) e `logServerErrorDetail=false` na URL JDBC (D3) | Config | TEX-02; LGPD |
| `paciente.Cpf` (record: normaliza e valida) | Domínio | PAC-02 a PAC-06 |
| `paciente.Paciente` (entidade) + `PacienteRepository` | Domínio / Repository | PAC-01, PAC-09 |
| `paciente.PacienteService`, `PacienteController`, `PacienteMapper`, `NovoPacienteRequest`, `PacienteResponse` | Service / Controller | PAC-01 a PAC-13 |
| `sala.Sala` + `SalaRepository`, `SalaService`, `SalaController`, `SalaMapper`, `NovaSalaRequest`, `SalaResponse` | todas | SAL-01 a SAL-07 |
| `SalaRepositoryTest` (`@DataJpaTest` contra o PostgreSQL, só leitura) | Teste de integração | SAL-05 e SAL-06 (consulta `existeComNome`, D12). **Entrou na T5, fora do plano original; aprovado pelo autor.** Motivo: nenhum cenário do PDF exercita essa consulta JPQL escrita à mão, e sem ele ela só seria testada com Mockito (R2). Atende também a §3 da constituição e ao diferencial "teste de integração com o PostgreSQL local" do PDF. Ver R2 e R7. |
| `tipoexame.TipoExame` + `TipoExameRepository`, `TipoExameService`, `TipoExameController`, `TipoExameMapper`, `NovoTipoExameRequest`, `TipoExameResponse` | todas | TEX-01 a TEX-04 |

Nenhuma migration nova: as tabelas já existem na V1.

## Rotas

| Rota | Método | Sucesso |
|---|---|---|
| `/pacientes` | `POST` | `201 Created`, corpo `PacienteResponse`, cabeçalho `Location` |
| `/pacientes/{id}` | `GET` | `200 OK`, corpo `PacienteResponse` |
| `/salas` | `POST` | `201 Created`, corpo `SalaResponse` |
| `/tipos-exame` | `POST` | `201 Created`, corpo `TipoExameResponse` |

O PDF deixa o método a critério do candidato. `POST` para criar e `GET` para buscar são o padrão REST.
- O `Location` só existe em paciente, apontando para `/pacientes/{id}`, que responde a GET.
- Sala e tipo de exame não têm rota de busca (fora de escopo). Um `Location` para lá apontaria para uma URL que dá 404. A RFC 9110 permite o `201` sem `Location`, e o id já vem no corpo.

## Decisões técnicas

**D1. Pacotes por feature (`paciente`, `sala`, `tipoexame`, `comum`), com as camadas dentro de cada um.**
- Alternativa: pacotes por camada (`controller`, `service`, `repository`...). Descartada porque espalha cada feature por quatro pastas. Por feature, quem lê a 01 abre uma pasta só.
- As camadas continuam separadas pelas classes e pela regra de dependência (constituição §5): controller → service → domínio/repository.

**D2. Códigos HTTP das categorias de erro (pendente desde a D8 do plano 00).**

| Categoria (constituição) | HTTP | Exemplo |
|---|---|---|
| dados inválidos | `400 Bad Request` | CPF inválido, campo obrigatório ausente, JSON malformado |
| não encontrado | `404 Not Found` | paciente inexistente |
| conflito | `409 Conflict` | CPF ou nome de sala repetido; horário ocupado (spec 03) |
| regra de negócio | `422 Unprocessable Content` (no Spring: `HttpStatus.UNPROCESSABLE_ENTITY`) | sala inativa, transição de status proibida (specs 03 e 04) |

- Alternativa para a regra de negócio: `409` ou `400`. Descartadas: com `422`, quem consome a API distingue "os dados estão mal formados" (400) de "os dados estão certos, mas a operação não é permitida" (422). A exceção `RegraDeNegocioException` só é criada na spec 03, quando houver o primeiro uso.

**D3. Formato do erro: `ProblemDetail` (RFC 9457) com `title` por categoria e `detail` em português.**
- `title`: "Dados inválidos", "Não encontrado", "Conflito". `detail`: a mensagem da spec ("CPF inválido", "Paciente 99 não encontrado", "Já existe paciente com este CPF").
- Erros de validação de campos (PAC-08, SAL-04, TEX-02, TEX-03) trazem também a propriedade `campos`, com um item por campo: `[{"campo": "nome", "mensagem": "é obrigatório"}]`.
- O `TratadorDeErros` sobrescreve métodos do `ResponseEntityExceptionHandler` para as mensagens do Spring saírem em português (§6):
  - corpo ilegível (JSON malformado, data inválida, texto onde se espera número, número fora do limite do `int`): 400. Quando o JSON é bem formado e o problema é o valor de um campo, o `detail` diz qual: "Valor inválido para o campo dataNascimento." (sem repetir o valor). O `TratadorDeErros` reconhece esse caso pela `JsonMappingException` com caminho (inclui a `MismatchedInputException` e o "out of range" do Jackson); o JSON malformado (`JsonParseException`) fica com a mensagem genérica. Ajuste feito na T6, por achado do revisor;
  - parâmetro de rota com tipo errado (`/pacientes/abc`): 400;
  - método não suportado (`GET /salas`): 405;
  - `Content-Type` não suportado: 415;
  - rota inexistente (`NoResourceFoundException`): 404.
- **Rede de segurança 1:** qualquer outra exceção do Spring MVC passa pelo `handleExceptionInternal` sobrescrito. Ela mantém o status do Spring, mas troca o `detail` por uma mensagem genérica em português. Se o status for 5xx, a exceção vai para o log, como na rede de segurança 2.
  - Cuidado: as sobrescritas acima também terminam no `handleExceptionInternal`. Por isso ele **só troca o `detail` quando o corpo ainda é o padrão do Spring**, isto é, quando chega vazio (`body == null`) porque nenhuma sobrescrita montou a mensagem. Assim as mensagens específicas e os `campos` são preservados.
- **Rede de segurança 2:** um `@ExceptionHandler(Exception.class)` responde `500` como `ProblemDetail`, com "Erro interno inesperado" e sem detalhe interno. A exceção vai para o log. Esse caminho é só para defeito da aplicação, nunca para erro do cliente.
- **LGPD, na resposta:** nenhuma mensagem repete o CPF enviado. "CPF inválido" e "Já existe paciente com este CPF" bastam. O `detail` de erro de banco **nunca** usa a mensagem do PostgreSQL (D4).
- **LGPD, no log:** em violação de unicidade, o PostgreSQL devolve "Key (cpf)=(...) already exists", e o Hibernate registra esse texto no log. A URL JDBC do `application.yml` ganha `logServerErrorDetail=false`. Com isso, o driver não inclui o detalhe do servidor, que traz o valor, nas exceções nem no log.

**D4. Unicidade: checagem no service + tradução da constraint do banco.**
- O service consulta antes de gravar (`existsByCpf`; `existeComNome`, D12) e lança `ConflitoException` com a mensagem da spec.
- Duas requisições simultâneas podem passar as duas pela consulta. A segunda esbarra em `uk_paciente_cpf` ou `uk_sala_nome` (plano 00, D3). O `TratadorDeErros` trata `DataIntegrityViolationException` e lê o nome da constraint (`org.hibernate.exception.ConstraintViolationException.getConstraintName()`):
  - `uk_paciente_cpf`: 409, "Já existe paciente com este CPF";
  - `uk_sala_nome`: 409, "Já existe sala com este nome";
  - outra que começa com `ck_`: 400, "Os dados enviados violam uma regra de validação";
  - qualquer outro caso (outra `uk_`/`ex_`, FK sem nome explícito como `agendamento_paciente_id_fkey`, nome nulo): 409, "A operação conflita com dados já existentes". Esse caso também pode esconder um defeito (o Hibernate devolve o nome da coluna numa violação de NOT NULL), então ele deixa um `log.warn` com o nome da constraint, nunca com os valores.
- O `detail` sempre é um desses textos fixos, nunca a mensagem do banco. Nunca `500` (§6).
- Alternativa: confiar só no banco, sem a consulta. Descartada porque a consulta deixa o caso comum explícito e testável com Mockito; o banco fica como garantia sob concorrência (§8).

**D5. CPF como objeto de domínio (`Cpf`), validado no service, não por Bean Validation.**
- `Cpf.de(String)` tira os espaços das pontas, aceita só os dois formatos da PAC-06 (regex `\d{11}` ou `\d{3}\.\d{3}\.\d{3}-\d{2}`), recusa os dígitos todos iguais (PAC-04), confere os dois dígitos verificadores (PAC-03) e guarda só os 11 dígitos (PAC-02). Se falhar, lança `DadosInvalidosException("CPF inválido")`.
- Na entidade, o CPF é gravado como `String` (os 11 dígitos), sem conversor JPA.
- O construtor compacto do record também valida os 11 dígitos, então não existe `Cpf` inválido em memória, nem criado com `new Cpf(...)`. O valor vindo do cliente passa sempre por `Cpf.de`, que trata os formatos.
- "Espaços nas pontas" (PAC-06) inclui tab e quebra de linha (`strip()`), que costumam vir de copiar e colar. Espaço no meio continua recusado.
- O `toString` mostra só os 2 últimos dígitos (`Cpf[***.***.***-25]`). O `toString` padrão do record imprimiria o CPF inteiro em qualquer log (LGPD). Os 2 últimos são os dígitos verificadores, calculados a partir dos 9 primeiros, então não revelam nada a mais.
- Alternativa: anotação `@CpfValido` de Bean Validation no DTO. Descartada: a constituição (§5) põe a validação de CPF no domínio, e o service ainda precisaria normalizar de novo. Consequência aceita: se faltar o nome **e** o CPF for inválido, a resposta só fala do nome. O Bean Validation roda antes, e o CPF é validado na correção seguinte.

**D6. Validação de entrada com Bean Validation nos DTOs (`record`).**
- `NovoPacienteRequest`: `@NotBlank nome`, `@NotBlank cpf`, `@NotNull dataNascimento`, `@Email email`, tamanhos da D7.
- `NovaSalaRequest`: `@NotBlank nome`, `Boolean ativa` (pode vir nulo, ver SAL-02).
- `NovoTipoExameRequest`: `@NotBlank nome`, `@NotNull @Positive Integer duracaoMinutos`.
- `accept-float-as-int: false`: sem isso, o Jackson converte `duracaoMinutos: 1.5` em `1` sem avisar. Com a opção desligada, vira `400` (TEX-02: "inteiro"). Entra na T6, junto com o primeiro teste que a exercita.
- **PAC-09 não usa `@PastOrPresent`**: essa anotação lê o relógio do sistema, não o `Clock` injetado (§7). A regra fica na fábrica da entidade (`Paciente.novo(..., LocalDate hoje)`), e o service passa `LocalDate.now(clock)`.

**D7. Tamanho máximo dos textos, igual ao das colunas da V1.** **[Aprovado; specs 01 e 02 atualizadas]**
- `nome` (paciente, sala, tipo de exame) e `email`: até 150 caracteres. `telefone`: até 20.
- Motivo: a V1 já limita as colunas (achado 5 do revisor na feature 00). Sem `@Size` no DTO, um telefone de 21 caracteres chega ao banco e vira erro de banco. Com `@Size`, vira `400` com o campo e a mensagem.
- Alternativa: aumentar as colunas numa migration nova. Descartada: 150 e 20 já cobrem os dados reais, e o limite continuaria existindo, só maior.
- Como a spec 01 dizia só "telefone: texto livre", o limite **é uma regra nova**. As tabelas "Dados" das specs 01 e 02 passaram a trazer os limites, com os critérios PAC-13, SAL-07 e TEX-04.

**D8. Opcionais em branco viram `null`.** **[Aprovado; PAC-10 atualizada]**
- `telefone: ""` ou `email: "  "` são gravados e devolvidos como `null`.
- **Onde:** no construtor compacto do `NovoPacienteRequest`. O Jackson chama esse construtor ao ler o JSON, **antes** do `@Valid`. Assim o `@Email` já recebe `null`.
  - O lugar importa. O `@Email` aceita `""`, mas recusa `"  "` (procura o `@` e não acha). Se a conversão ficasse no service, `email: "  "` daria 400 antes de chegar lá, contrariando a PAC-10.
  - Por isso, o teste da PAC-10 é feito no `PacienteControllerTest`, pelo HTTP, e não só no service.
- Motivo: sem esta regra, o banco guardaria `""` e a resposta mostraria `email: ""`, contrariando "voltam como `null`" (PAC-10).
- Alternativa: recusar o vazio com `400`. Descartada porque é mais rígida que a spec, que trata os campos como opcionais.

**D9. Espaços nas pontas.**
- Nome de sala: removidos na fábrica `Sala.nova` (SAL-06). O service **primeiro cria a entidade em memória**, depois consulta a unicidade com `sala.getNome()`, já sem espaços, e só então grava. Assim o `strip` acontece num lugar só. O banco recusa se a aplicação esquecer (`ck_sala_nome_sem_espacos`).
- Um nome só com espaços Unicode que o `@NotBlank` deixa passar (como U+2003) fica vazio depois do `strip` e é recusado pela fábrica com `DadosInvalidosException` ("O nome da sala é obrigatório"). Consequência aceita: esse caso raro responde 400 **sem** a propriedade `campos`, enquanto o nome vazio comum responde com `campos`.
- Consequência aceita: o `@Size(max = 150)` do DTO roda antes da fábrica e conta os espaços das pontas. Um nome de 150 caracteres com um espaço de cada lado é recusado.
- Nome de paciente e de tipo de exame: gravados como vieram. As specs não pedem para tirar os espaços das pontas deles, e o banco só exige que não sejam vazios.

**D10. Entidades e conversão.**
- Entidades com `@Getter` e `@NoArgsConstructor(access = PROTECTED)`, sem setters, criadas por fábrica estática (`Paciente.novo(...)`, `Sala.nova(...)`, `TipoExame.novo(...)`). As regras de criação ficam na fábrica: data de nascimento, `ativa` padrão `true`, `strip` do nome da sala.
- MapStruct **só de entidade para resposta** (`PacienteMapper.paraResposta`...). A criação passa pela fábrica, e não pelo MapStruct, para não pular as regras.
- **O service chama o mapper e devolve o DTO de resposta.** O controller só recebe e devolve DTOs, e o `@WebMvcTest` não precisa do mapper, porque o service é mockado. Nos testes de service, o mapper é o real (`new PacienteMapperImpl()`), e não um mock, para a conversão também ser testada.
- Alternativa: MapStruct também de request para entidade. Descartada pelo mesmo motivo: precisaria de setters ou de construtor público, e as regras ficariam fora do domínio.
- `@GeneratedValue(strategy = IDENTITY)`: casa com o `GENERATED BY DEFAULT AS IDENTITY` da V1 (plano 00, D1).

**D11. O primeiro teste real da MD-02 (plano 00, R1 e R13).**
- Com as entidades `Paciente`, `Sala` e `TipoExame`, o `AgendaExamesApplicationTests` passa a fazer o `validate` conferir as colunas dessas três tabelas. A tabela `agendamento` só é conferida na spec 03.

**D12. Unicidade do nome da sala com `lower()`, como o índice.**
- `SalaRepository.existeComNome(String nome)` com `@Query("select count(s) > 0 from Sala s where lower(s.nome) = lower(:nome)")`.
- Alternativa: `existsByNomeIgnoreCase`, derivado pelo Spring Data. Descartada porque usa `upper()`, e o índice `uk_sala_nome` usa `lower()` (R1). Com a mesma função, a consulta e o banco decidem igual.

## Rastreabilidade

| Critério | Componente | Teste (`@DisplayName` começa com o ID) |
|---|---|---|
| PAC-01 | `PacienteService.cadastrar`, `PacienteController` | `PacienteServiceTest`, `PacienteControllerTest` (201, corpo e `Location`) |
| PAC-02 | `Cpf.de` | `CpfTest` (com máscara → 11 dígitos) |
| PAC-03 | `Cpf.de` | `CpfTest`; `PacienteControllerTest` (400, "CPF inválido") |
| PAC-04 | `Cpf.de` | `CpfTest` (`@ParameterizedTest` de `000...` a `999...`) |
| PAC-05 | `Cpf.de` | `CpfTest` (10 e 12 dígitos) |
| PAC-06 | `Cpf.de` | `CpfTest` (aceitos: só dígitos, máscara, espaços nas pontas; recusados: letra, pontuação fora do lugar, espaço no meio) |
| PAC-07 | `PacienteService` + `TratadorDeErros` (D4) | `PacienteServiceTest` (CPF já existe → `ConflitoException`); `PacienteControllerTest` (409); `TratadorDeErrosTest` (`uk_paciente_cpf` → 409) |
| PAC-08 | `NovoPacienteRequest` + `TratadorDeErros` | `PacienteControllerTest` (400 com `campos` listando nome, cpf e dataNascimento) |
| PAC-09 | `Paciente.novo` | `PacienteTest` (amanhã recusado, hoje aceito); `PacienteServiceTest` (com `Clock` fixo) |
| PAC-10 | `NovoPacienteRequest` (`@Email` + construtor compacto, D8) | `PacienteControllerTest`: sem opcionais → 201 e `null`; `email: ""`, `email: "  "` e `telefone: "  "` → 201 e `null`; `ana@` → 400 |
| PAC-11 | `PacienteService.buscar` | `PacienteServiceTest`, `PacienteControllerTest` (200) |
| PAC-12 | `PacienteService.buscar` | `PacienteServiceTest`; `PacienteControllerTest` (404, "Paciente 99 não encontrado") |
| PAC-13 (D7) | `@Size` | `PacienteControllerTest`, `@ParameterizedTest` por campo: nome com 150 aceito e 151 recusado, telefone com 20 e 21, e-mail com 150 e 151. A recusa confere `campos[].campo` |
| SAL-01 | `SalaService`, `SalaController` | `SalaServiceTest`, `SalaControllerTest` (201) |
| SAL-02 | `Sala.nova` | `SalaTest` (`ativa` nulo → `true`) |
| SAL-03 | `Sala.nova` | `SalaTest` |
| SAL-04 | `NovaSalaRequest` | `SalaControllerTest` (ausente e só espaços → 400) |
| SAL-05 | `SalaService` + `TratadorDeErros` | `SalaServiceTest`; `SalaControllerTest` (409); `TratadorDeErrosTest` (`uk_sala_nome` → 409) |
| SAL-06 | `Sala.nova` (`strip`) + `SalaRepository.existeComNome` (`lower`, D12) | `SalaTest` (nome sem espaços); `SalaServiceTest` (" sala rx 1 " → consulta "sala rx 1" → conflito); `SalaRepositoryTest` (a consulta no PostgreSQL acha "sala rx 1" e "SALA RX 1") |
| SAL-07 (D7) | `@Size` | `SalaControllerTest` (150 aceito, 151 recusado) |
| TEX-01 | `TipoExameService`, `TipoExameController` | `TipoExameServiceTest`, `TipoExameControllerTest` (201) |
| TEX-02 | `@NotNull @Positive`, D6 | `TipoExameControllerTest` (0, negativo, ausente, `null`, `1.5` e `40.0` → 400; acima do limite do `int` → 400 indicando o campo, nunca 500; `"40"` como texto → aceito, R9) |
| TEX-03 | `NovoTipoExameRequest` | `TipoExameControllerTest` (ausente e só espaços → 400) |
| TEX-04 (D7) | `@Size` | `TipoExameControllerTest` (150 aceito, 151 recusado) |
| §6 (erros do Spring e inesperados) | `TratadorDeErros` | `TratadorDeErrosTest`: JSON malformado e parâmetro de tipo errado → 400; número fora do limite do campo num JSON bem formado → 400 indicando o campo; método errado → 405; `Content-Type` errado → 415; rota inexistente → 404; exceção qualquer → 500. Todos com `detail` em português |
| §6 (constraints, D4) | `TratadorDeErros` | `TratadorDeErrosTest`: `uk_paciente_cpf` e `uk_sala_nome` → 409 com a mensagem da spec; `ck_` desconhecida → 400; nome nulo e FK → 409 genérico. Em nenhum caso o `detail` contém o texto do banco |
| MD-02 (D11) | entidades | `AgendaExamesApplicationTests` (o contexto sobe com `validate`) |

## Riscos e dúvidas

- **R1. Resolvido (D12).** O `existsByNomeIgnoreCase` do Spring Data compara com `upper()`, e o índice `uk_sala_nome` usa `lower()`. As duas funções divergem em alguns caracteres Unicode (`ſ`, por exemplo), e a consulta poderia dar conflito onde o banco aceitaria. Por isso a consulta usa `lower()`, como o índice.
- **R2. As consultas de unicidade só são testadas com Mockito.**
  - `existsByCpf` é derivada pelo Spring Data, sem consulta escrita à mão. O caminho real contra o banco é coberto pelo `CenariosDoEnunciadoTest` (cenário "CPF já existente com máscara"), na última tarefa da feature 05.
  - `existeComNome` (D12) é JPQL escrito à mão. O Spring Data valida a sintaxe quando o contexto sobe, então o `AgendaExamesApplicationTests` pega erro de sintaxe. Se o Hibernate não aceitar `count(s) > 0` no `select`, a alternativa é `select case when count(s) > 0 then true else false end`.
  - Nenhum cenário do PDF cadastra sala repetida. Por isso a T5 ganhou o `SalaRepositoryTest` (`@DataJpaTest` contra o PostgreSQL de desenvolvimento). Ele confirma que o JPQL roda no banco real e compara sem diferenciar maiúsculas. Ele **não** distingue `lower()` de `upper()`: os dois casos de teste passariam com qualquer um. A escolha de `lower()` se sustenta pelo motivo da D12. O teste só **lê** a massa inicial, pelo motivo da R7.
- **R3. Leitura do nome da constraint (D4).** O Hibernate 6.6 tira o nome do texto da mensagem do PostgreSQL (`violates unique constraint "..."`). Conferido no banco real: com `logServerErrorDetail=false`, o nome continua na mensagem e o CPF sai. Dois riscos:
  - o `TratadorDeErrosTest` monta a exceção à mão, então a integração real só é exercida pelo `CenariosDoEnunciadoTest`;
  - a extração depende do texto em inglês. Se o `lc_messages` do servidor mudar para português, `uk_paciente_cpf` deixa de ser reconhecida e a resposta cai no 409 genérico. A imagem Docker do projeto usa o padrão, em inglês.
- **R4. Limite de tamanho em dois lugares.** O `@Size` dos DTOs (D7) repete o tamanho das colunas da V1. Se uma coluna mudar numa migration nova, o `@Size` precisa mudar junto.
- **R5. `toString` dos records com CPF (LGPD).** O `NovoPacienteRequest` e o `PacienteResponse` são records, e o `toString` padrão deles imprime o CPF inteiro. Hoje nada registra esses objetos no log, mas o log de DEBUG do Spring MVC registraria o corpo da requisição. O `Cpf` já esconde o número no `toString` (D5). Os dois records ficam para a revisão de LGPD depois do obrigatório (item 4 de "O último commit", no CLAUDE.md).
- **R6. Número JSON em campo de texto.** Por padrão, o Jackson aceita `"cpf": 52998224725` (sem aspas) e o converte para o texto `"52998224725"`. O resultado é um dos dois formatos da PAC-06, então é aceito. Um CPF que começa com 0, enviado como número, perde o zero, fica com 10 dígitos e é recusado. Fica para a revisão final decidir se vale desligar essa conversão.
- **R7. O id não volta no rollback.** No PostgreSQL, um `INSERT` desfeito por rollback já gastou o número da sequência (`IDENTITY`). Um teste que grava no banco de desenvolvimento, mesmo com `@Transactional`, faz o próximo id deixar de ser o esperado: o paciente deixaria de ser o id 5 do PDF. Por isso o `SalaRepositoryTest` só lê, e o caso negativo usa um nome que ninguém cadastraria à mão. O banco de desenvolvimento não fica garantido no estado da massa de qualquer jeito: todo POST manual na API em execução também gasta ids e acrescenta linhas. **Afeta a feature 05:** o `CenariosDoEnunciadoTest` grava (cenários "Agendar no horário de um agendamento cancelado" e "Cadastrar paciente válido", que esperam o id 5). Ele precisa de um banco recriado a cada execução, ou de reiniciar as sequências antes de cada cenário.
- **R8. Espaço não separável (NBSP, U+00A0) no nome da sala.** Nem o `strip()` (Java) nem o `btrim` (V1) nem o `@NotBlank` o tratam como espaço. Assim, `"nome": "\u00A0"` cria uma sala de nome invisível, e "Sala RX 1\u00A0" convive com "Sala RX 1". O caso é raro e fica registrado; a correção seria tratar também `Character.isSpaceChar` na fábrica.
- **R9. Número inteiro enviado como texto.** Por padrão, o Jackson aceita `"duracaoMinutos": "40"` (com aspas) e o converte para `40`. Já `"1.5"` e `"40.0"` como texto são recusados com 400. O comportamento fica documentado no `TipoExameControllerTest`. É o mesmo tipo de caso da R6 (CPF como número): a revisão final decide se vale desligar a conversão de escalares (`ALLOW_COERCION_OF_SCALARS`), avaliando o efeito nos dois.
- **R10. Campo dentro de lista no `detail`.** O `caminho()` do `TratadorDeErros` junta os nomes com ponto, então um índice de lista sairia como `itens.[0].campo`, e não `itens[0].campo`. Nenhum DTO das specs 01 e 02 tem lista. Se a spec 03 ou a 05 trouxer lista num corpo JSON, corrigir a junção e cobrir com teste.
