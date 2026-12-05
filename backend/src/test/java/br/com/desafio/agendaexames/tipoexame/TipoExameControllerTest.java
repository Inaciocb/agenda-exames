package br.com.desafio.agendaexames.tipoexame;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rota POST /tipos-exame (spec 02): status HTTP, corpo e ProblemDetail. O service é mockado. */
@WebMvcTest(TipoExameController.class)
class TipoExameControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TipoExameService service;

    private ResultActions postTiposExame(String json) throws Exception {
        return mvc.perform(post("/tipos-exame").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Resposta fixa do service mockado. */
    private void serviceCadastraComId5() {
        when(service.cadastrar(any())).thenReturn(new TipoExameResponse(5L, "Ressonância de joelho", 40));
    }

    @Test
    @DisplayName("TEX-01: cadastro de tipo de exame responde 201 com id, nome e duração, sem Location")
    void cadastroDeTipoDeExame() throws Exception {
        serviceCadastraComId5();

        postTiposExame("{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": 40}")
                .andExpect(status().isCreated())
                // Sem GET /tipos-exame/{id} (fora de escopo), não há URL para o Location apontar (plano 01, Rotas).
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().json("{\"id\": 5, \"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": 40}",
                        JsonCompareMode.STRICT));

        ArgumentCaptor<NovoTipoExameRequest> recebido = ArgumentCaptor.forClass(NovoTipoExameRequest.class);
        verify(service).cadastrar(recebido.capture());
        assertThat(recebido.getValue()).isEqualTo(new NovoTipoExameRequest("Ressonância de joelho", 40));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5"})
    @DisplayName("TEX-02: duração zero ou negativa responde 400 no campo duracaoMinutos")
    void duracaoNaoPositiva(String duracao) throws Exception {
        postTiposExame("{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": " + duracao + "}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[*].campo").value(contains("duracaoMinutos")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("deve ser maior que zero"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"nome\": \"Ressonância de joelho\"}",
                            "{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": null}"})
    @DisplayName("TEX-02: duração ausente ou null responde 400 no campo duracaoMinutos")
    void semDuracao(String json) throws Exception {
        postTiposExame(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("duracaoMinutos")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatória"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.5", "40.0"})
    @DisplayName("TEX-02: duração com casas decimais responde 400, em vez de ser truncada (plano 01, D6)")
    void duracaoNaoInteira(String duracao) throws Exception {
        postTiposExame("{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": " + duracao + "}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo duracaoMinutos."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("TEX-02: duração maior que o limite de um inteiro responde 400 indicando o campo, nunca 500")
    void duracaoForaDoInteiro() throws Exception {
        postTiposExame("{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": 3000000000}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo duracaoMinutos."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("TEX-02: duração inteira enviada como texto (\"40\") é aceita, como o Jackson faz por padrão (plano 01, R9)")
    void duracaoComoTexto() throws Exception {
        serviceCadastraComId5();

        postTiposExame("{\"nome\": \"Ressonância de joelho\", \"duracaoMinutos\": \"40\"}")
                .andExpect(status().isCreated());

        ArgumentCaptor<NovoTipoExameRequest> recebido = ArgumentCaptor.forClass(NovoTipoExameRequest.class);
        verify(service).cadastrar(recebido.capture());
        assertThat(recebido.getValue().duracaoMinutos()).isEqualTo(40);
    }

    @Test
    @DisplayName("TEX-03: sem nome responde 400 no campo nome")
    void semNome() throws Exception {
        postTiposExame("{\"duracaoMinutos\": 40}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("TEX-03: nome vazio ou só com espaços responde 400 no campo nome")
    void nomeEmBranco(String nome) throws Exception {
        postTiposExame("{\"nome\": \"" + nome + "\", \"duracaoMinutos\": 40}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("TEX-04: nome com exatamente 150 caracteres é aceito")
    void nomeNoLimite() throws Exception {
        serviceCadastraComId5();

        postTiposExame("{\"nome\": \"" + "a".repeat(150) + "\", \"duracaoMinutos\": 40}")
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("TEX-04: nome com 151 caracteres responde 400 no campo nome")
    void nomeAcimaDoLimite() throws Exception {
        postTiposExame("{\"nome\": \"" + "a".repeat(151) + "\", \"duracaoMinutos\": 40}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("deve ter no máximo 150 caracteres"));

        verifyNoInteractions(service);
    }
}
