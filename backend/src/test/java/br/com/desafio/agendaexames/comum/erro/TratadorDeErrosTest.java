package br.com.desafio.agendaexames.comum.erro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testa o TratadorDeErros (plano 01, D2 a D4) com um controller que existe só neste teste.
 * Toda resposta de erro precisa ser um ProblemDetail com o detail em português (constituição §6).
 */
@WebMvcTest(controllers = TratadorDeErrosTest.ControllerDeTeste.class)
// Classe aninhada em classe de teste fica fora da varredura de componentes; por isso o @Import.
@Import(TratadorDeErrosTest.ControllerDeTeste.class)
class TratadorDeErrosTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    private MockMvc mvc;

    /** A resposta não pode trazer nada do texto que o banco devolveu (LGPD; plano 01, D3 e D4). */
    private static ResultMatcher semTextoDoBanco() {
        return ResultMatcher.matchAll(
                content().string(not(containsString("16899535009"))),
                content().string(not(containsString("Key ("))),
                content().string(not(containsString("duplicate key"))));
    }

    // ---------------------------------------------------------------- categorias da constituição (D2)

    @Test
    @DisplayName("D2: dados inválidos viram 400 com a mensagem da exceção")
    void dadosInvalidos() throws Exception {
        mvc.perform(get("/teste/dados-invalidos"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("CPF inválido"));
    }

    @Test
    @DisplayName("D2: não encontrado vira 404 com a mensagem da exceção")
    void naoEncontrado() throws Exception {
        mvc.perform(get("/teste/nao-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Paciente 99 não encontrado"));
    }

    @Test
    @DisplayName("D2: conflito vira 409 com a mensagem da exceção")
    void conflito() throws Exception {
        mvc.perform(get("/teste/conflito"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Já existe paciente com este CPF"));
    }

    @Test
    @DisplayName("D2: regra de negócio vira 422 com a mensagem da exceção")
    void regraDeNegocio() throws Exception {
        mvc.perform(get("/teste/regra-de-negocio"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("A sala 'Sala RX 2' está inativa"));
    }

    // ---------------------------------------------------------------- validação de campos (D3)

    @Test
    @DisplayName("D3: campos inválidos viram 400 com a lista 'campos', um item por campo")
    void camposInvalidos() throws Exception {
        mvc.perform(post("/teste/validacao").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Um ou mais campos são inválidos."))
                .andExpect(jsonPath("$.campos[*].campo").value(containsInAnyOrder("nome", "numero")))
                // Cada mensagem ligada ao seu campo: as duas são diferentes de propósito.
                .andExpect(jsonPath("$.campos[?(@.campo == 'nome')].mensagem").value(contains("é obrigatório")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'numero')].mensagem").value(contains("deve ser informado")));
    }

    // ---------------------------------------------------------------- erros do próprio Spring (D3, §6)

    @Test
    @DisplayName("§6: JSON malformado vira 400 em português")
    void jsonMalformado() throws Exception {
        mvc.perform(post("/teste/validacao").contentType(MediaType.APPLICATION_JSON).content("{\"nome\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("O corpo da requisição está malformado ou ilegível."));
    }

    @Test
    @DisplayName("§6: valor de tipo errado num campo do JSON vira 400 indicando o campo")
    void valorDeTipoErradoNoCorpo() throws Exception {
        mvc.perform(post("/teste/validacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Ana\", \"numero\": \"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo numero."));
    }

    @Test
    @DisplayName("§6: número fora do limite do campo, num JSON bem formado, vira 400 indicando o campo")
    void numeroForaDoLimiteNoCorpo() throws Exception {
        mvc.perform(post("/teste/validacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Ana\", \"numero\": 3000000000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo numero."));
    }

    @Test
    @DisplayName("ST-12: valor fora de um enum vira 400 indicando o campo e listando os valores aceitos")
    void valorForaDoEnum() throws Exception {
        mvc.perform(post("/teste/enum").contentType(MediaType.APPLICATION_JSON).content("{\"cor\": \"ROXO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo cor. Valores aceitos: AZUL, VERDE."));
    }

    @Test
    @DisplayName("§6: parâmetro de rota com tipo errado vira 400 em português")
    void parametroDeTipoErrado() throws Exception {
        mvc.perform(get("/teste/numero/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o parâmetro id."));
    }

    @Test
    @DisplayName("§6: método HTTP não suportado vira 405 em português")
    void metodoNaoSuportado() throws Exception {
        mvc.perform(delete("/teste/validacao"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Método não permitido"))
                .andExpect(jsonPath("$.detail").value("O método DELETE não é suportado nesta rota."));
    }

    @Test
    @DisplayName("§6: Content-Type não suportado vira 415 em português")
    void contentTypeNaoSuportado() throws Exception {
        mvc.perform(post("/teste/validacao").contentType(MediaType.TEXT_PLAIN).content("nome=Ana"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Tipo de conteúdo não suportado"))
                .andExpect(jsonPath("$.detail").value("O tipo de conteúdo enviado não é suportado. Use application/json."));
    }

    @Test
    @DisplayName("§6: rota inexistente vira 404 em português")
    void rotaInexistente() throws Exception {
        mvc.perform(get("/rota-que-nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Rota não encontrada."));
    }

    @Test
    @DisplayName("AGD-11: parâmetro obrigatório ausente vira 400 dizendo qual parâmetro (plano 05, D6)")
    void parametroObrigatorioAusente() throws Exception {
        mvc.perform(get("/teste/parametro-obrigatorio"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("O parâmetro data é obrigatório."));
    }

    @Test
    @DisplayName("§6: outro erro 400 do Spring sem tratamento próprio mantém o status e ganha mensagem genérica em português")
    void redeDeSegurancaDoSpring() throws Exception {
        // Cabeçalho obrigatório ausente: o TratadorDeErros não sobrescreve esse caso de propósito.
        mvc.perform(get("/teste/cabecalho-obrigatorio"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("A requisição não pôde ser processada."));
    }

    @Test
    @DisplayName("§6: erro 5xx do Spring sem tratamento próprio vira 500 genérico em português")
    void redeDeSegurancaDoSpring5xx() throws Exception {
        // A rota não declara {id}, mas o método pede @PathVariable: o Spring lança MissingPathVariableException (500).
        mvc.perform(get("/teste/sem-variavel"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Erro interno"))
                .andExpect(jsonPath("$.detail").value("Erro interno inesperado."));
    }

    @Test
    @DisplayName("§6: erro 4xx do Spring sem tratamento próprio, diferente de 400, ganha título genérico em português")
    void redeDeSegurancaDoSpring4xx() {
        // Chamada direta (mesmo pacote): provocar um 406 pelo MockMvc não deixaria escrever o corpo.
        ResponseEntity<Object> resposta = new TratadorDeErros().handleExceptionInternal(
                new Exception("mensagem padrão"), null, new HttpHeaders(), HttpStatus.NOT_ACCEPTABLE,
                new ServletWebRequest(new MockHttpServletRequest()));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
        ProblemDetail corpo = (ProblemDetail) resposta.getBody();
        assertThat(corpo.getTitle()).isEqualTo("Requisição não atendida");
        assertThat(corpo.getDetail()).isEqualTo("A requisição não pôde ser processada.");
    }

    @Test
    @DisplayName("§6: exceção inesperada vira 500 sem expor detalhes internos")
    void excecaoInesperada() throws Exception {
        mvc.perform(get("/teste/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Erro interno"))
                .andExpect(jsonPath("$.detail").value("Erro interno inesperado."))
                .andExpect(content().string(not(containsString("detalhe interno"))));
    }

    // ---------------------------------------------------------------- violações de constraint do banco (D4)

    @Test
    @DisplayName("D4/PAC-07: violação de uk_paciente_cpf vira 409 com a mensagem da spec, sem o texto do banco")
    void violacaoCpfRepetido() throws Exception {
        mvc.perform(get("/teste/integridade").param("constraint", "uk_paciente_cpf"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Já existe paciente com este CPF"))
                .andExpect(semTextoDoBanco());
    }

    @Test
    @DisplayName("D4/SAL-05: violação de uk_sala_nome vira 409 com a mensagem da spec")
    void violacaoNomeDeSalaRepetido() throws Exception {
        mvc.perform(get("/teste/integridade").param("constraint", "uk_sala_nome"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Já existe sala com este nome"))
                .andExpect(semTextoDoBanco());
    }

    @Test
    @DisplayName("D4: violação de CHECK desconhecida vira 400 genérico, sem o texto do banco")
    void violacaoDeCheckDesconhecida() throws Exception {
        mvc.perform(get("/teste/integridade").param("constraint", "ck_qualquer_regra"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Os dados enviados violam uma regra de validação."))
                .andExpect(semTextoDoBanco());
    }

    @Test
    @DisplayName("D4: violação de chave estrangeira vira 409 genérico")
    void violacaoDeChaveEstrangeira() throws Exception {
        mvc.perform(get("/teste/integridade").param("constraint", "agendamento_paciente_id_fkey"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("A operação conflita com dados já existentes."))
                .andExpect(semTextoDoBanco());
    }

    @Test
    @DisplayName("D4: violação sem nome de constraint vira 409 genérico")
    void violacaoSemNome() throws Exception {
        mvc.perform(get("/teste/integridade"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("A operação conflita com dados já existentes."))
                .andExpect(semTextoDoBanco());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "ex_agendamento_sala     | A sala já tem um exame nesse horário",
            "ex_agendamento_paciente | O paciente já tem um exame nesse horário"})
    @DisplayName("AG-12: violação de exclusão do agendamento vira 409 com mensagem própria, sem os horários do banco")
    void violacaoDeExclusaoDoAgendamento(String constraint, String mensagem) throws Exception {
        mvc.perform(get("/teste/exclusao").param("constraint", constraint))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value(mensagem))
                .andExpect(content().string(not(containsString("2027-12-10"))));
    }

    @Test
    @DisplayName("AG-12: mensagem com o padrão de exclusão, mas de outro SQLState, não é lida (vira 409 genérico)")
    void padraoDeExclusaoEmOutroErro() throws Exception {
        mvc.perform(get("/teste/exclusao").param("constraint", "ex_agendamento_sala").param("sqlState", "23502"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A operação conflita com dados já existentes."));
    }

    @Test
    @DisplayName("AG-12: corrida que termina em deadlock no banco vira 409, nunca 500")
    void deadlockNaCorrida() throws Exception {
        mvc.perform(get("/teste/deadlock"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Outra operação disputou os mesmos dados ao mesmo tempo. Tente de novo."))
                .andExpect(semTextoDoBanco());
    }

    @Test
    @DisplayName("MD-06: alteração simultânea recusada pela trava otimista vira 409, nunca 500")
    void alteracaoSimultanea() throws Exception {
        mvc.perform(get("/teste/alteracao-simultanea"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value(
                        "O agendamento foi alterado por outra requisição ao mesmo tempo. Consulte e tente de novo."));
    }

    // ---------------------------------------------------------------- controller só deste teste

    record ExemploRequest(
            @NotBlank(message = "é obrigatório") String nome,
            @NotNull(message = "deve ser informado") Integer numero) {
    }

    enum Cor { AZUL, VERDE }

    record ExemploComEnum(Cor cor) {
    }

    @RestController
    static class ControllerDeTeste {

        @GetMapping("/teste/dados-invalidos")
        void dadosInvalidos() {
            throw new DadosInvalidosException("CPF inválido");
        }

        @GetMapping("/teste/nao-encontrado")
        void naoEncontrado() {
            throw new NaoEncontradoException("Paciente 99 não encontrado");
        }

        @GetMapping("/teste/conflito")
        void conflito() {
            throw new ConflitoException("Já existe paciente com este CPF");
        }

        @GetMapping("/teste/regra-de-negocio")
        void regraDeNegocio() {
            throw new RegraDeNegocioException("A sala 'Sala RX 2' está inativa");
        }

        @PostMapping("/teste/enum")
        String comEnum(@RequestBody ExemploComEnum request) {
            return "ok";
        }

        @PostMapping("/teste/validacao")
        String validacao(@Valid @RequestBody ExemploRequest request) {
            return "ok";
        }

        @GetMapping("/teste/numero/{id}")
        String numero(@PathVariable Long id) {
            return "ok";
        }

        @GetMapping("/teste/cabecalho-obrigatorio")
        String cabecalhoObrigatorio(@RequestHeader("X-Origem") String origem) {
            return "ok";
        }

        @GetMapping("/teste/parametro-obrigatorio")
        String parametroObrigatorio(@RequestParam String data) {
            return "ok";
        }

        @GetMapping("/teste/sem-variavel")
        String semVariavel(@PathVariable Long id) {
            return "ok";
        }

        @GetMapping("/teste/inesperado")
        void inesperado() {
            throw new IllegalStateException("detalhe interno que não pode vazar");
        }

        /**
         * Simula a violação de exclusão (23P01) como o Hibernate 6.6 a entrega: sem o nome na
         * ConstraintViolationException, só na mensagem do PostgreSQL (plano 03, R1).
         */
        @GetMapping("/teste/exclusao")
        void exclusao(@RequestParam String constraint, @RequestParam(defaultValue = "23P01") String sqlState) {
            SQLException doBanco = new SQLException("ERROR: conflicting key value violates exclusion constraint \""
                    + constraint + "\"\n  Detail: Key (sala_id, tsrange(inicio, fim, '[)'::text))="
                    + "(1, [\"2027-12-10 08:05:00\",\"2027-12-10 08:20:00\")) conflicts with existing key.", sqlState);
            throw new DataIntegrityViolationException("could not execute statement",
                    new ConstraintViolationException("could not execute statement", doBanco, null));
        }

        /** Simula o que o Spring Data entrega quando o @Version recusa a gravação. */
        @GetMapping("/teste/alteracao-simultanea")
        void alteracaoSimultanea() {
            throw new ObjectOptimisticLockingFailureException("Agendamento", 1L);
        }

        /** Simula o deadlock (40P01) que o Spring traduz para CannotAcquireLockException. */
        @GetMapping("/teste/deadlock")
        void deadlock() {
            throw new org.springframework.dao.CannotAcquireLockException("could not execute statement",
                    new SQLException("ERROR: deadlock detected. Detail: Key (cpf)=(16899535009)", "40P01"));
        }

        /** Simula o que o Spring Data entrega quando o PostgreSQL recusa a gravação. */
        @GetMapping("/teste/integridade")
        void integridade(@RequestParam(required = false) String constraint) {
            SQLException doBanco = new SQLException(
                    "ERROR: duplicate key value violates unique constraint. Detail: Key (cpf)=(16899535009) already exists.");
            throw new DataIntegrityViolationException(
                    "could not execute statement; Key (cpf)=(16899535009)",
                    new ConstraintViolationException("could not execute statement", doBanco, constraint));
        }
    }
}
