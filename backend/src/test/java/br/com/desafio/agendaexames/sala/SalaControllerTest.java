package br.com.desafio.agendaexames.sala;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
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

/** Rota POST /salas (spec 02): status HTTP, corpo e ProblemDetail. O service é mockado. */
@WebMvcTest(SalaController.class)
class SalaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SalaService service;

    private ResultActions postSalas(String json) throws Exception {
        return mvc.perform(post("/salas").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Resposta fixa do service mockado. As regras (padrão de 'ativa', strip) são testadas em SalaTest e SalaServiceTest. */
    private void serviceCadastraComId5() {
        when(service.cadastrar(any())).thenReturn(new SalaResponse(5L, "Sala RM 1", true));
    }

    /** O que o controller entregou ao service. */
    private NovaSalaRequest recebidoPeloService() {
        ArgumentCaptor<NovaSalaRequest> recebido = ArgumentCaptor.forClass(NovaSalaRequest.class);
        verify(service).cadastrar(recebido.capture());
        return recebido.getValue();
    }

    @Test
    @DisplayName("SAL-01: cadastro de sala responde 201 com id, nome e ativa, sem Location")
    void cadastroDeSala() throws Exception {
        serviceCadastraComId5();

        postSalas("{\"nome\": \"Sala RM 1\", \"ativa\": true}")
                .andExpect(status().isCreated())
                // Sem GET /salas/{id} (fora de escopo), não há URL para o Location apontar (plano 01, Rotas).
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().json("{\"id\": 5, \"nome\": \"Sala RM 1\", \"ativa\": true}",
                        JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("SAL-02: sem 'ativa', a requisição é aceita e chega ao service com ativa nulo")
    void semAtiva() throws Exception {
        serviceCadastraComId5();

        postSalas("{\"nome\": \"Sala RM 1\"}").andExpect(status().isCreated());

        assertThat(recebidoPeloService().ativa()).isNull();
    }

    @Test
    @DisplayName("SAL-03: ativa = false chega ao service como false")
    void salaInativa() throws Exception {
        serviceCadastraComId5();

        postSalas("{\"nome\": \"Sala RM 1\", \"ativa\": false}").andExpect(status().isCreated());

        assertThat(recebidoPeloService().ativa()).isFalse();
    }

    @Test
    @DisplayName("SAL-04: sem nome responde 400 no campo nome, sem chamar o service")
    void semNome() throws Exception {
        postSalas("{\"ativa\": true}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("SAL-04: nome vazio ou só com espaços responde 400 no campo nome")
    void nomeEmBranco(String nome) throws Exception {
        postSalas("{\"nome\": \"" + nome + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("SAL-05: nome repetido responde 409 com a mensagem da spec")
    void nomeRepetido() throws Exception {
        when(service.cadastrar(any())).thenThrow(new ConflitoException("Já existe sala com este nome"));

        postSalas("{\"nome\": \"Sala RX 1\"}")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Já existe sala com este nome"));
    }

    @Test
    @DisplayName("SAL-07: nome com exatamente 150 caracteres é aceito")
    void nomeNoLimite() throws Exception {
        serviceCadastraComId5();

        postSalas("{\"nome\": \"" + "a".repeat(150) + "\"}").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("SAL-07: nome com 151 caracteres responde 400 no campo nome")
    void nomeAcimaDoLimite() throws Exception {
        postSalas("{\"nome\": \"" + "a".repeat(151) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("nome")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("deve ter no máximo 150 caracteres"));

        verifyNoInteractions(service);
    }
}
