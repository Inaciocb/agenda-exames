package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.PacienteResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.SalaResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.TipoExameResumo;
import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import br.com.desafio.agendaexames.comum.erro.RegraDeNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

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

/** Rota POST /agendamentos (spec 03): status HTTP, corpo e ProblemDetail de cada categoria. O service é mockado. */
@WebMvcTest(AgendamentoController.class)
class AgendamentoControllerTest {

    private static final String VALIDO =
            "{\"pacienteId\": 3, \"salaId\": 1, \"tipoExameId\": 1, \"inicio\": \"2027-12-10T08:30:00\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AgendamentoService service;

    private ResultActions postAgendamentos(String json) throws Exception {
        return mvc.perform(post("/agendamentos").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    @DisplayName("AG-01: agendamento válido responde 201 com o JSON do PDF, sem Location")
    void agendamentoValido() throws Exception {
        when(service.agendar(any())).thenReturn(new AgendamentoResponse(5L,
                new PacienteResumo(3L, "Carla Mendes Souza"),
                new SalaResumo(1L, "Sala RX 1"),
                new TipoExameResumo(1L, "Raio-X de tórax", 15),
                LocalDateTime.of(2027, 12, 10, 8, 30), LocalDateTime.of(2027, 12, 10, 8, 45),
                StatusAgendamento.AGENDADO, null));

        postAgendamentos(VALIDO)
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().json("""
                        {"id": 5,
                         "paciente": {"id": 3, "nome": "Carla Mendes Souza"},
                         "sala": {"id": 1, "nome": "Sala RX 1"},
                         "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                         "inicio": "2027-12-10T08:30:00",
                         "fim": "2027-12-10T08:45:00",
                         "status": "AGENDADO",
                         "motivoCancelamento": null}""", JsonCompareMode.STRICT));

        ArgumentCaptor<NovoAgendamentoRequest> recebido = ArgumentCaptor.forClass(NovoAgendamentoRequest.class);
        verify(service).agendar(recebido.capture());
        assertThat(recebido.getValue())
                .isEqualTo(new NovoAgendamentoRequest(3L, 1L, 1L, LocalDateTime.of(2027, 12, 10, 8, 30)));
    }

    @ParameterizedTest(name = "sem {0}")
    @CsvSource(delimiter = '|', value = {
            "pacienteId  | {\"salaId\": 1, \"tipoExameId\": 1, \"inicio\": \"2027-12-10T08:30:00\"}",
            "salaId      | {\"pacienteId\": 3, \"tipoExameId\": 1, \"inicio\": \"2027-12-10T08:30:00\"}",
            "tipoExameId | {\"pacienteId\": 3, \"salaId\": 1, \"inicio\": \"2027-12-10T08:30:00\"}",
            "inicio      | {\"pacienteId\": 3, \"salaId\": 1, \"tipoExameId\": 1}"})
    @DisplayName("AG-10: cada campo ausente responde 400 indicando o campo, sem chamar o service")
    void campoAusente(String campo, String json) throws Exception {
        postAgendamentos(json)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[*].campo").value(contains(campo)))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"amanhã", "2027-12-10", "2027-13-10T08:30:00", "10/12/2027 08:30",
            "2027-12-10T08:30:00Z", "2027-12-10T08:30:00-03:00", ""})
    @DisplayName("AG-10: inicio em formato inválido ou com fuso responde 400 indicando o campo")
    void inicioInvalido(String inicio) throws Exception {
        postAgendamentos(VALIDO.replace("2027-12-10T08:30:00", inicio))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo inicio."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("AG-11: dados inválidos vêm antes de não encontrado (paciente 99 sem inicio → 400)")
    void dadosInvalidosAntesDeNaoEncontrado() throws Exception {
        when(service.agendar(any())).thenThrow(new NaoEncontradoException("Paciente 99 não encontrado"));

        postAgendamentos("{\"pacienteId\": 99, \"salaId\": 1, \"tipoExameId\": 1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("inicio")));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("AG-09: referência inexistente responde 404 com a mensagem do service")
    void naoEncontrado() throws Exception {
        when(service.agendar(any())).thenThrow(new NaoEncontradoException("Sala 99 não encontrada"));

        postAgendamentos(VALIDO)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Sala 99 não encontrada"));
    }

    @Test
    @DisplayName("AG-07: sala inativa responde 422 com a mensagem do service")
    void salaInativa() throws Exception {
        when(service.agendar(any())).thenThrow(new RegraDeNegocioException("A sala 'Sala RX 2' está inativa"));

        postAgendamentos(VALIDO)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("A sala 'Sala RX 2' está inativa"));
    }

    @Test
    @DisplayName("AG-08: agendar no passado responde 422 com a mensagem do service")
    void noPassado() throws Exception {
        when(service.agendar(any())).thenThrow(new RegraDeNegocioException("Não é permitido agendar no passado"));

        postAgendamentos(VALIDO)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("Não é permitido agendar no passado"));
    }

    @Test
    @DisplayName("AG-02: conflito de horário responde 409 com a mensagem do service")
    void conflito() throws Exception {
        when(service.agendar(any()))
                .thenThrow(new ConflitoException("A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15"));

        postAgendamentos(VALIDO)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15"));
    }
}
