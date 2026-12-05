# Tarefas 01 + 02: Pacientes, salas e tipos de exame

Plano: [`plan.md`](plan.md). Specs: [`01`](spec.md) e [`02`](../02-salas-tipos-exame/spec.md).

Cada tarefa termina com `cd backend && ./mvnw test` inteiro verde (o banco precisa estar no ar) e passa pelo revisor antes do commit.

- [x] **T1 - Infraestrutura comum: `Clock` e tratamento de erros**
  - **Critérios:** §6 e §7 da constituição; D2, D3 e D4 do plano.
  - **Arquivos:**
    - `comum/ClockConfig.java`;
    - `comum/erro/`: `DadosInvalidosException`, `NaoEncontradoException`, `ConflitoException` e `TratadorDeErros`;
    - `application.yml`: `logServerErrorDetail=false` na URL JDBC (D3);
    - teste `comum/erro/TratadorDeErrosTest.java`.
  - **O teste:** usa `@WebMvcTest(controllers = TratadorDeErrosTest.ControllerDeTeste.class)` **mais** `@Import(TratadorDeErrosTest.ControllerDeTeste.class)`. O `ControllerDeTeste` é uma **classe estática aninhada** no próprio teste e lança cada exceção. Por ser aninhada em classe de teste, ela fica fora da varredura de componentes (`TestTypeExcludeFilter`). Por isso precisa do `@Import`, e pelo mesmo motivo as rotas de teste não aparecem no `AgendaExamesApplicationTests`.
  - **Como verificar:** todas as respostas são `ProblemDetail` com `detail` em português.
    - Cada categoria sai com o status da D2. `MethodArgumentNotValidException` traz `campos`.
    - Erros do Spring: JSON malformado e parâmetro de tipo errado dão 400, método errado dá 405, `Content-Type` errado dá 415 e rota inexistente dá 404. O teste confere o **texto exato** de cada `detail`, para provar que a rede de segurança 1 não apaga as mensagens específicas.
    - Exceção qualquer dá 500 com "Erro interno inesperado".
    - `DataIntegrityViolationException` com `uk_paciente_cpf` ou `uk_sala_nome` dá 409 com a mensagem da spec. Com `ck_` desconhecida dá 400. Com nome nulo ou FK dá 409 genérico. O `detail` nunca contém o texto do banco.
  - **Commit:** `feat: tratamento de erros com ProblemDetail e Clock da clínica`

- [x] **T2 - CPF como objeto de domínio**
  - **Critérios:** PAC-02 a PAC-06.
  - **Arquivos:** `paciente/Cpf.java`; `paciente/CpfTest.java` (JUnit puro, `@ParameterizedTest` para os formatos e as sequências repetidas).
  - **Commit:** `feat: validação e normalização de CPF`

- [x] **T3 - Cadastro e busca de paciente: domínio, repository e service**
  - **Critérios:** PAC-01, PAC-07, PAC-09, PAC-10 (opcionais em branco viram `null` no construtor compacto do `NovoPacienteRequest`, D8), PAC-11, PAC-12; MD-02 para a tabela `paciente` (D11).
  - **Arquivos:**
    - `paciente/`: `Paciente`, `PacienteRepository`, `PacienteService`, `NovoPacienteRequest`, `PacienteResponse` e `PacienteMapper`;
    - testes: `PacienteTest` e `NovoPacienteRequestTest` (JUnit puro), e `PacienteServiceTest` (Mockito, `Clock` fixo, mapper real `PacienteMapperImpl`).
  - **Como verificar:** além dos testes, o `AgendaExamesApplicationTests` continua verde. Agora ele confere de verdade as colunas de `paciente` com o `validate`.
  - **Commit:** `feat: cadastro e busca de paciente no service`

- [x] **T4 - Rotas de paciente**
  - **Critérios:** PAC-01, PAC-03, PAC-07, PAC-08, PAC-10 (inclusive `email: "  "` → 201 e `null`), PAC-11, PAC-12 e PAC-13 (limite aceito e limite+1 recusado, por campo). São as respostas HTTP de cada um.
  - **Arquivos:** `paciente/PacienteController.java`; `PacienteControllerTest` (`@WebMvcTest` + MockMvc, service mockado).
  - **Commit:** `feat: rotas POST /pacientes e GET /pacientes/{id}`

- [x] **T5 - Cadastro de sala**
  - **Critérios:** SAL-01 a SAL-07; MD-02 para a tabela `sala`.
  - **Arquivos:**
    - `sala/`: `Sala`, `SalaRepository` (`existeComNome` com `lower`, D12), `SalaService`, `NovaSalaRequest`, `SalaResponse`, `SalaMapper` e `SalaController`;
    - testes: `SalaTest`, `SalaServiceTest`, `SalaControllerTest` e `SalaRepositoryTest`.
  - **Acréscimo aprovado pelo autor durante a T5:** o `SalaRepositoryTest` (`@DataJpaTest` contra o PostgreSQL de desenvolvimento, só leitura) cobre SAL-05 e SAL-06 na consulta `existeComNome` (D12). Entrou porque nenhum cenário do PDF exercita essa consulta JPQL escrita à mão, que de outro modo só seria testada com Mockito. Detalhes na tabela de componentes e nas R2 e R7 do plano.
  - **Commit:** `feat: cadastro de sala`

- [x] **T6 - Cadastro de tipo de exame**
  - **Critérios:** TEX-01 a TEX-04; MD-02 para a tabela `tipo_exame`.
  - **Arquivos:**
    - `tipoexame/`: `TipoExame`, `TipoExameRepository`, `TipoExameService`, `NovoTipoExameRequest`, `TipoExameResponse`, `TipoExameMapper` e `TipoExameController`;
    - `application.yml`: `spring.jackson.deserialization.accept-float-as-int: false` (D6), testado aqui com `duracaoMinutos: 1.5` → 400;
    - testes: `TipoExameServiceTest` e `TipoExameControllerTest`.
  - **Acréscimo por achado do revisor:** o `TratadorDeErros` passou a indicar o campo também quando o número passa do limite do `int` (`JsonMappingException` com caminho, e não só `MismatchedInputException`), com teste no `TratadorDeErrosTest`. O plano registra o ajuste na D3 e o risco R9 (inteiro como texto).
  - **Commit:** `feat: cadastro de tipo de exame`
