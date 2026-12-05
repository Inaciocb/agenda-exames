package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rotas de paciente (spec 01): status HTTP, corpo e ProblemDetail de cada categoria de erro.
 * O service é mockado; o TratadorDeErros entra no contexto do @WebMvcTest por ser um @RestControllerAdvice.
 */
@WebMvcTest(PacienteController.class)
class PacienteControllerTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PacienteService service;

    private ResultActions postPacientes(String json) throws Exception {
        return mvc.perform(post("/pacientes").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Corpo do cenário "Cadastrar paciente válido" do PDF, com telefone e e-mail trocáveis. */
    private static String elisa(String telefoneJson, String emailJson) {
        return """
                {"nome": "Elisa Martins Costa", "cpf": "905.127.386-02", "dataNascimento": "1990-05-05",
                 "telefone": %s, "email": %s}
                """.formatted(telefoneJson, emailJson);
    }

    /** O service mockado devolve o que recebeu, com id 5: assim a resposta mostra o que chegou ao service. */
    private void serviceCadastraComId5() {
        when(service.cadastrar(any())).thenAnswer(chamada -> {
            NovoPacienteRequest r = chamada.getArgument(0);
            return new PacienteResponse(5L, r.nome(), "90512738602", r.dataNascimento(), r.telefone(), r.email());
        });
    }

    // ------------------------------------------------------------------ POST /pacientes

    @Test
    @DisplayName("PAC-01: cadastro válido (corpo do PDF) responde 201 com a resposta do PDF e o Location do novo paciente")
    void cadastroValido() throws Exception {
        serviceCadastraComId5();

        // Requisição exatamente como no cenário "Cadastrar paciente válido" do PDF: sem o campo email.
        postPacientes("""
                {"nome": "Elisa Martins Costa", "cpf": "905.127.386-02", "dataNascimento": "1990-05-05",
                 "telefone": "(11) 90000-0005"}
                """)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/pacientes/5"))
                // Corpo exatamente como o do PDF, inclusive "email": null presente.
                .andExpect(content().json("""
                        {"id": 5, "nome": "Elisa Martins Costa", "cpf": "90512738602",
                         "dataNascimento": "1990-05-05", "telefone": "(11) 90000-0005", "email": null}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("PAC-01: o Location aponta para o recurso, sem a query string da requisição")
    void locationSemQueryString() throws Exception {
        serviceCadastraComId5();

        mvc.perform(post("/pacientes?origem=teste").contentType(MediaType.APPLICATION_JSON)
                        .content(elisa("null", "null")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/pacientes/5"));
    }

    @Test
    @DisplayName("PAC-03: CPF inválido responde 400 com a mensagem \"CPF inválido\"")
    void cpfInvalido() throws Exception {
        when(service.cadastrar(any())).thenThrow(new DadosInvalidosException("CPF inválido"));

        postPacientes(elisa("null", "null").replace("905.127.386-02", "529.982.247-26"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("CPF inválido"));
    }

    @Test
    @DisplayName("PAC-07: CPF repetido responde 409 com a mensagem da spec")
    void cpfRepetido() throws Exception {
        when(service.cadastrar(any())).thenThrow(new ConflitoException("Já existe paciente com este CPF"));

        postPacientes(elisa("null", "null").replace("905.127.386-02", "168.995.350-09"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Já existe paciente com este CPF"));
    }

    @Test
    @DisplayName("PAC-08: sem nome, CPF e data de nascimento responde 400 indicando cada campo, sem chamar o service")
    void camposObrigatorios() throws Exception {
        postPacientes("{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[*].campo").value(containsInAnyOrder("nome", "cpf", "dataNascimento")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'nome')].mensagem").value(contains("é obrigatório")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'cpf')].mensagem").value(contains("é obrigatório")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'dataNascimento')].mensagem").value(contains("é obrigatória")));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"   \""})
    @DisplayName("PAC-08: nome vazio ou só com espaços responde 400 no campo nome")
    void nomeEmBranco(String nomeJson) throws Exception {
        postPacientes(elisa("null", "null").replace("\"Elisa Martins Costa\"", nomeJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"   \""})
    @DisplayName("PAC-08: CPF vazio ou só com espaços responde 400 no campo cpf")
    void cpfEmBranco(String cpfJson) throws Exception {
        postPacientes(elisa("null", "null").replace("\"905.127.386-02\"", cpfJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("cpf")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("D3: data de nascimento em formato inválido responde 400 indicando o campo")
    void dataInvalida() throws Exception {
        postPacientes(elisa("null", "null").replace("1990-05-05", "1990-13-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo dataNascimento."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("PAC-10: sem telefone e e-mail, o cadastro é aceito e eles voltam null")
    void semOpcionais() throws Exception {
        serviceCadastraComId5();

        postPacientes("""
                {"nome": "Elisa Martins Costa", "cpf": "905.127.386-02", "dataNascimento": "1990-05-05"}
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"telefone\": null, \"email\": null}", JsonCompareMode.LENIENT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"  \""})
    @DisplayName("PAC-10: telefone e e-mail em branco são aceitos (201) e chegam ao service como null")
    void opcionaisEmBranco(String emBrancoJson) throws Exception {
        serviceCadastraComId5();

        postPacientes(elisa(emBrancoJson, emBrancoJson))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"telefone\": null, \"email\": null}", JsonCompareMode.LENIENT));

        ArgumentCaptor<NovoPacienteRequest> recebido = ArgumentCaptor.forClass(NovoPacienteRequest.class);
        verify(service).cadastrar(recebido.capture());
        assertThat(recebido.getValue().telefone()).isNull();
        assertThat(recebido.getValue().email()).isNull();
    }

    @Test
    @DisplayName("PAC-10: e-mail sem formato válido responde 400 no campo email")
    void emailInvalido() throws Exception {
        postPacientes(elisa("null", "\"ana@\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("email")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("deve ser um e-mail válido"));

        verifyNoInteractions(service);
    }

    // ------------------------------------------------------------------ PAC-13: tamanhos máximos

    /** E-mail válido com o tamanho pedido: parte local de 64 caracteres (o máximo do @Email) + domínio. */
    private static String emailComTamanho(int tamanho) {
        String local = "a".repeat(64);
        int resto = tamanho - local.length() - 1 - ".com".length(); // 1 = "@"
        String rotulo1 = "b".repeat(resto / 2);
        String rotulo2 = "c".repeat(resto - rotulo1.length() - 1);   // 1 = "." entre os rótulos
        String email = local + "@" + rotulo1 + "." + rotulo2 + ".com";
        assertThat(email).hasSize(tamanho);
        return email;
    }

    static Stream<Arguments> noLimite() {
        return Stream.of(
                Arguments.of("nome", "a".repeat(150)),
                Arguments.of("telefone", "9".repeat(20)),
                Arguments.of("email", emailComTamanho(150)));
    }

    static Stream<Arguments> acimaDoLimite() {
        return Stream.of(
                Arguments.of("nome", "a".repeat(151), "deve ter no máximo 150 caracteres"),
                Arguments.of("telefone", "9".repeat(21), "deve ter no máximo 20 caracteres"),
                Arguments.of("email", emailComTamanho(151), "deve ter no máximo 150 caracteres"));
    }

    private static String comCampo(String campo, String valor) {
        String nome = campo.equals("nome") ? valor : "Elisa Martins Costa";
        String telefone = campo.equals("telefone") ? valor : "(11) 90000-0005";
        String email = campo.equals("email") ? valor : "elisa@exemplo.com";
        return """
                {"nome": "%s", "cpf": "905.127.386-02", "dataNascimento": "1990-05-05",
                 "telefone": "%s", "email": "%s"}
                """.formatted(nome, telefone, email);
    }

    @ParameterizedTest(name = "{0} no limite")
    @MethodSource("noLimite")
    @DisplayName("PAC-13: texto exatamente no limite é aceito")
    void textoNoLimite(String campo, String valor) throws Exception {
        serviceCadastraComId5();

        postPacientes(comCampo(campo, valor)).andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "{0} acima do limite")
    @MethodSource("acimaDoLimite")
    @DisplayName("PAC-13: texto um caractere acima do limite responde 400 indicando o campo")
    void textoAcimaDoLimite(String campo, String valor, String mensagem) throws Exception {
        postPacientes(comCampo(campo, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains(campo)))
                .andExpect(jsonPath("$.campos[0].mensagem").value(mensagem));

        verifyNoInteractions(service);
    }

    // ------------------------------------------------------------------ GET /pacientes/{id}

    @Test
    @DisplayName("PAC-11: buscar paciente existente responde 200 com os dados dele")
    void buscarExistente() throws Exception {
        when(service.buscar(1L)).thenReturn(new PacienteResponse(1L, "Ana Paula Rocha", "52998224725",
                LocalDate.of(1988, 3, 14), "(11) 90000-0001", "ana.rocha@exemplo.com"));

        mvc.perform(get("/pacientes/1"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": 1, "nome": "Ana Paula Rocha", "cpf": "52998224725", "dataNascimento": "1988-03-14",
                         "telefone": "(11) 90000-0001", "email": "ana.rocha@exemplo.com"}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("PAC-12: buscar paciente inexistente responde 404 com a mensagem da spec")
    void buscarInexistente() throws Exception {
        when(service.buscar(99L)).thenThrow(new NaoEncontradoException("Paciente 99 não encontrado"));

        mvc.perform(get("/pacientes/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Paciente 99 não encontrado"));
    }
}
