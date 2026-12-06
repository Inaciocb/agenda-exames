package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.PacienteResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.SalaResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.TipoExameResumo;
import br.com.desafio.agendaexames.comum.PaginaResponse;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rotas POST /agendamentos (spec 03), PATCH /agendamentos/{id}/status (spec 04) e GET /agendamentos (spec 05): status HTTP, corpo e ProblemDetail de cada categoria. O service é mockado. */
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

    // ---------------------------------------------------------------- PATCH /agendamentos/{id}/status (spec 04)

    private static final String ACEITOS = "AGENDADO, CONFIRMADO, REALIZADO, CANCELADO";

    private ResultActions patchStatus(String id, String json) throws Exception {
        return mvc.perform(patch("/agendamentos/" + id + "/status").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    @DisplayName("ST-01: confirmar o agendamento 1 responde 200 com id 1 e status CONFIRMADO (cenário 9 do PDF)")
    void confirmar() throws Exception {
        when(service.mudarStatus(eq(1L), any())).thenReturn(new AgendamentoResponse(1L,
                new PacienteResumo(1L, "Ana Paula Rocha"),
                new SalaResumo(1L, "Sala RX 1"),
                new TipoExameResumo(1L, "Raio-X de tórax", 15),
                LocalDateTime.of(2027, 12, 10, 8, 0), LocalDateTime.of(2027, 12, 10, 8, 15),
                StatusAgendamento.CONFIRMADO, null));

        patchStatus("1", "{\"status\": \"CONFIRMADO\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("CONFIRMADO"))
                .andExpect(jsonPath("$.motivoCancelamento").value(nullValue()));

        verify(service).mudarStatus(1L, new MudarStatusRequest(StatusAgendamento.CONFIRMADO, null));
    }

    @Test
    @DisplayName("ST-02: cancelar com motivo responde 200 com o motivo, e o motivo do corpo chega ao service")
    void cancelarComMotivo() throws Exception {
        when(service.mudarStatus(eq(3L), any())).thenReturn(new AgendamentoResponse(3L,
                new PacienteResumo(3L, "Carla Mendes Souza"),
                new SalaResumo(2L, "Sala US 1"),
                new TipoExameResumo(2L, "Ultrassom de abdome total", 30),
                LocalDateTime.of(2027, 12, 10, 9, 0), LocalDateTime.of(2027, 12, 10, 9, 30),
                StatusAgendamento.CANCELADO, "Paciente desistiu"));

        patchStatus("3", "{\"status\": \"CANCELADO\", \"motivoCancelamento\": \"Paciente desistiu\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.motivoCancelamento").value("Paciente desistiu"));

        verify(service).mudarStatus(3L, new MudarStatusRequest(StatusAgendamento.CANCELADO, "Paciente desistiu"));
    }

    @Test
    @DisplayName("ST-05: status final responde 422 com a mensagem da entidade (cenário 10 do PDF)")
    void statusFinal() throws Exception {
        when(service.mudarStatus(eq(4L), any()))
                .thenThrow(new RegraDeNegocioException("CANCELADO é um status final e não pode ser alterado"));

        patchStatus("4", "{\"status\": \"CONFIRMADO\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("CANCELADO é um status final e não pode ser alterado"));
    }

    @Test
    @DisplayName("ST-08: cancelar sem motivo responde 422 (cenário 11 do PDF)")
    void cancelarSemMotivo() throws Exception {
        when(service.mudarStatus(eq(3L), any())).thenThrow(new RegraDeNegocioException("O cancelamento exige um motivo"));

        patchStatus("3", "{\"status\": \"CANCELADO\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("O cancelamento exige um motivo"));
    }

    @Test
    @DisplayName("ST-11: agendamento inexistente responde 404")
    void agendamentoInexistente() throws Exception {
        when(service.mudarStatus(eq(99L), any())).thenThrow(new NaoEncontradoException("Agendamento 99 não encontrado"));

        patchStatus("99", "{\"status\": \"CONFIRMADO\"}")
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Agendamento 99 não encontrado"));
    }

    @ParameterizedTest(name = "corpo {0}")
    @ValueSource(strings = {"{}", "{\"status\": null}", "{\"motivoCancelamento\": \"x\"}"})
    @DisplayName("ST-12: status ausente responde 400 indicando o campo e listando os valores aceitos, sem chamar o service")
    void statusAusente(String json) throws Exception {
        patchStatus("1", json)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[*].campo").value(contains("status")))
                .andExpect(jsonPath("$.campos[0].mensagem").value("é obrigatório. Valores aceitos: " + ACEITOS));

        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "status {0}")
    @ValueSource(strings = {"\"ADIADO\"", "\"confirmado\"", "\"\"", "1", "\"1\""})
    @DisplayName("ST-12: status fora da lista responde 400 listando os valores aceitos, sem chamar o service")
    void statusDesconhecido(String valor) throws Exception {
        patchStatus("1", "{\"status\": " + valor + "}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Valor inválido para o campo status. Valores aceitos: " + ACEITOS + "."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("ST-14: dados inválidos vêm antes de não encontrado (id 99 com status ADIADO → 400)")
    void statusInvalidoAntesDeNaoEncontrado() throws Exception {
        when(service.mudarStatus(eq(99L), any())).thenThrow(new NaoEncontradoException("Agendamento 99 não encontrado"));

        patchStatus("99", "{\"status\": \"ADIADO\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("Plano 04, D3: motivo acima de 500 caracteres responde 400 indicando o campo")
    void motivoLongoDemais() throws Exception {
        patchStatus("3", "{\"status\": \"CANCELADO\", \"motivoCancelamento\": \"" + "a".repeat(501) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("motivoCancelamento")));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("§6: id que não é número responde 400, nunca 500")
    void idNaoNumerico() throws Exception {
        patchStatus("abc", "{\"status\": \"CONFIRMADO\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"));

        verifyNoInteractions(service);
    }

    // ---------------------------------------------------------------- GET /agendamentos (spec 05)

    @Test
    @DisplayName("AGD-01: agenda do dia responde 200 no formato do PDF (conteudo, pagina, tamanho, totalElementos, totalPaginas)")
    void agendaDoDia() throws Exception {
        when(service.agendaDoDia(any(), any(), any(), anyInt(), anyInt())).thenReturn(new PaginaResponse<>(
                List.of(new AgendamentoResponse(4L,
                        new PacienteResumo(4L, "Diego Fernandes Alves"),
                        new SalaResumo(1L, "Sala RX 1"),
                        new TipoExameResumo(1L, "Raio-X de tórax", 15),
                        LocalDateTime.of(2027, 12, 10, 8, 30), LocalDateTime.of(2027, 12, 10, 8, 45),
                        StatusAgendamento.CANCELADO, "Paciente pediu para remarcar")),
                0, 20, 3, 1));

        mvc.perform(get("/agendamentos").param("data", "2027-12-10").param("salaId", "1")
                        .param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"conteudo": [{"id": 4,
                                       "paciente": {"id": 4, "nome": "Diego Fernandes Alves"},
                                       "sala": {"id": 1, "nome": "Sala RX 1"},
                                       "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                                       "inicio": "2027-12-10T08:30:00",
                                       "fim": "2027-12-10T08:45:00",
                                       "status": "CANCELADO",
                                       "motivoCancelamento": "Paciente pediu para remarcar"}],
                         "pagina": 0, "tamanho": 20, "totalElementos": 3, "totalPaginas": 1}""",
                        JsonCompareMode.STRICT));

        verify(service).agendaDoDia(LocalDate.of(2027, 12, 10), 1L, null, 0, 20);
    }

    @Test
    @DisplayName("AGD-05: sem os parâmetros opcionais, sem filtros, page 0 e size 20")
    void agendaComPadroes() throws Exception {
        when(service.agendaDoDia(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginaResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/agendamentos").param("data", "2027-12-10")).andExpect(status().isOk());

        verify(service).agendaDoDia(LocalDate.of(2027, 12, 10), null, null, 0, 20);
    }

    @Test
    @DisplayName("AGD-03: o filtro de status chega ao service")
    void agendaComStatus() throws Exception {
        when(service.agendaDoDia(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginaResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/agendamentos").param("data", "2027-12-10").param("status", "AGENDADO"))
                .andExpect(status().isOk());

        verify(service).agendaDoDia(LocalDate.of(2027, 12, 10), null, StatusAgendamento.AGENDADO, 0, 20);
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', value = {
            "page | -1  | deve ser maior ou igual a 0",
            "size | 0   | deve ser maior ou igual a 1",
            "size | 101 | deve ser no máximo 100"})
    @DisplayName("AGD-08: page negativo ou size fora de 1..100 responde 400 indicando o parâmetro, sem chamar o service")
    void limitesDaPaginacao(String parametro, String valor, String mensagem) throws Exception {
        mvc.perform(get("/agendamentos").param("data", "2027-12-10").param(parametro, valor))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("Um ou mais parâmetros são inválidos."))
                .andExpect(jsonPath("$.campos[*].campo").value(contains(parametro)))
                .andExpect(jsonPath("$.campos[0].mensagem").value(mensagem));

        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "page={0}, size={1}")
    @CsvSource({"0, 1", "0, 100", "7, 20"})
    @DisplayName("AGD-08: os limites são inclusivos: size 1 e 100 e page 0 são aceitos")
    void bordasAceitas(int page, int size) throws Exception {
        when(service.agendaDoDia(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginaResponse<>(List.of(), page, size, 0, 0));

        mvc.perform(get("/agendamentos").param("data", "2027-12-10")
                        .param("page", String.valueOf(page)).param("size", String.valueOf(size)))
                .andExpect(status().isOk());

        verify(service).agendaDoDia(LocalDate.of(2027, 12, 10), null, null, page, size);
    }

    @Test
    @DisplayName("AGD-11: sem data responde 400 dizendo que o parâmetro data é obrigatório")
    void semData() throws Exception {
        mvc.perform(get("/agendamentos").param("salaId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("O parâmetro data é obrigatório."));

        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', value = {
            "data   | 10/12/2027 | Valor inválido para o parâmetro data.",
            "data   | 2027-02-30 | Valor inválido para o parâmetro data.",
            "data   | ''         | O parâmetro data é obrigatório.",
            "salaId | abc        | Valor inválido para o parâmetro salaId.",
            "page   | um         | Valor inválido para o parâmetro page.",
            "status | ADIADO     | Valor inválido para o parâmetro status. Valores aceitos: AGENDADO, CONFIRMADO, REALIZADO, CANCELADO."})
    @DisplayName("AGD-11: data, salaId, status ou page em formato inválido responde 400 indicando o parâmetro")
    void parametroInvalido(String parametro, String valor, String mensagem) throws Exception {
        var requisicao = get("/agendamentos").param(parametro, valor);
        if (!parametro.equals("data")) {
            requisicao.param("data", "2027-12-10");
        }

        mvc.perform(requisicao)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value(mensagem));

        verifyNoInteractions(service);
    }
}
