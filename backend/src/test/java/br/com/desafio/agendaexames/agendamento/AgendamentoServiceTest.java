package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.PacienteResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.SalaResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.TipoExameResumo;
import br.com.desafio.agendaexames.comum.PaginaResponse;
import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import br.com.desafio.agendaexames.comum.erro.RegraDeNegocioException;
import br.com.desafio.agendaexames.paciente.Cpf;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.paciente.PacienteRepository;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.sala.SalaRepository;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import br.com.desafio.agendaexames.tipoexame.TipoExameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Cadastro de agendamento (spec 03; plano 03, D1 a D6), mudança de status (spec 04; plano 04, D2) e agenda do dia (spec 05). Mockito nos repositórios, mapper real e Clock fixo.
 * Os ids e nomes seguem a massa inicial do PDF.
 */
@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    /** "Agora" fixo: 2027-12-01 12:00 em São Paulo (15:00 UTC), antes das datas da massa. */
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2027-12-01T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    @Mock private PacienteRepository pacientes;
    @Mock private SalaRepository salas;
    @Mock private TipoExameRepository tiposExame;
    @Mock private AgendamentoRepository agendamentos;

    private AgendamentoService service;

    private final Paciente ana = comId(Paciente.novo("Ana Paula Rocha", Cpf.de("52998224725"),
            LocalDate.of(1988, 3, 14), null, null, LocalDate.of(2027, 12, 1)), 1L);
    private final Paciente carla = comId(Paciente.novo("Carla Mendes Souza", Cpf.de("34281346058"),
            LocalDate.of(2001, 7, 23), null, null, LocalDate.of(2027, 12, 1)), 3L);
    private final Sala salaRx1 = comId(Sala.nova("Sala RX 1", true), 1L);
    private final Sala salaUs1 = comId(Sala.nova("Sala US 1", true), 2L);
    private final Sala salaTc1 = comId(Sala.nova("Sala TC 1", true), 3L);
    private final Sala salaRx2 = comId(Sala.nova("Sala RX 2", false), 4L);
    private final TipoExame raioX = comId(TipoExame.novo("Raio-X de tórax", 15), 1L);
    private final TipoExame ultrassom = comId(TipoExame.novo("Ultrassom de abdome total", 30), 2L);
    private final TipoExame tomografia = comId(TipoExame.novo("Tomografia de crânio", 20), 3L);

    @BeforeEach
    void criarService() {
        service = new AgendamentoService(agendamentos, pacientes, salas, tiposExame,
                new AgendamentoMapperImpl(), RELOGIO);
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }

    private static LocalDateTime dia10(int hora, int minuto) {
        return LocalDateTime.of(2027, 12, 10, hora, minuto);
    }

    /** Agendamento já existente na massa, para devolver como conflito. */
    private Agendamento existente(Paciente paciente, Sala sala, TipoExame tipo, LocalDateTime inicio) {
        return Agendamento.agendar(paciente, sala, tipo, inicio, LocalDateTime.of(2027, 1, 1, 0, 0));
    }

    private void cadastrados(Paciente paciente, Sala sala, TipoExame tipo) {
        when(pacientes.findById(paciente.getId())).thenReturn(Optional.of(paciente));
        when(salas.findById(sala.getId())).thenReturn(Optional.of(sala));
        when(tiposExame.findById(tipo.getId())).thenReturn(Optional.of(tipo));
    }

    /** Simula o banco: ao gravar, o agendamento recebe o id 5 (o próximo depois da massa). */
    private void bancoGravaComId5() {
        when(agendamentos.saveAndFlush(any(Agendamento.class))).thenAnswer(chamada -> comId(chamada.getArgument(0), 5L));
    }

    @Test
    @DisplayName("AG-01: agendamento válido nasce AGENDADO, com fim calculado e os dados de paciente, sala e tipo")
    void agendamentoValido() {
        cadastrados(carla, salaRx1, raioX);
        bancoGravaComId5();

        AgendamentoResponse resposta = service.agendar(new NovoAgendamentoRequest(3L, 1L, 1L, dia10(8, 30)));

        assertThat(resposta).isEqualTo(new AgendamentoResponse(5L,
                new PacienteResumo(3L, "Carla Mendes Souza"),
                new SalaResumo(1L, "Sala RX 1"),
                new TipoExameResumo(1L, "Raio-X de tórax", 15),
                dia10(8, 30), dia10(8, 45), StatusAgendamento.AGENDADO, null));
        verify(agendamentos).primeiroConflitoNaSala(1L, dia10(8, 30), dia10(8, 45));
        verify(agendamentos).primeiroConflitoDoPaciente(3L, dia10(8, 30), dia10(8, 45));
    }

    @Test
    @DisplayName("AG-02: conflito de sala cita a sala e o horário do agendamento existente")
    void conflitoDeSala() {
        Paciente diego = comId(Paciente.novo("Diego Fernandes Alves", Cpf.de("71359820450"),
                LocalDate.of(1964, 1, 30), null, null, LocalDate.of(2027, 12, 1)), 4L);
        cadastrados(diego, salaRx1, raioX);
        when(agendamentos.primeiroConflitoNaSala(1L, dia10(8, 10), dia10(8, 25)))
                .thenReturn(Optional.of(existente(ana, salaRx1, raioX, dia10(8, 0))));

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(4L, 1L, 1L, dia10(8, 10))))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15");
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AG-05: conflito do paciente cita o horário do exame que ele já tem em outra sala")
    void conflitoDoPaciente() {
        cadastrados(carla, salaTc1, tomografia);
        when(agendamentos.primeiroConflitoDoPaciente(3L, dia10(9, 20), dia10(9, 40)))
                .thenReturn(Optional.of(existente(carla, salaUs1, ultrassom, dia10(9, 0))));

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(3L, 3L, 3L, dia10(9, 20))))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("O paciente já tem um exame entre 09:00 e 09:30 em outra sala");
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AG-07/AG-11: sala inativa responde regra de negócio, antes e sem consultar conflitos")
    void salaInativa() {
        cadastrados(ana, salaRx2, raioX);

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(1L, 4L, 1L, dia10(10, 0))))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A sala 'Sala RX 2' está inativa");
        verifyNoInteractions(agendamentos);
    }

    @Test
    @DisplayName("AG-08: o 'agora' vem do Clock da clínica; início igual a ele é recusado")
    void passadoPeloRelogio() {
        cadastrados(ana, salaRx1, raioX);

        assertThatThrownBy(() -> service.agendar(
                new NovoAgendamentoRequest(1L, 1L, 1L, LocalDateTime.of(2027, 12, 1, 12, 0))))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é permitido agendar no passado");
        verifyNoInteractions(agendamentos);
    }

    @Test
    @DisplayName("AG-08: o 'agora' é o do fuso da clínica (12:00 em São Paulo, 15:00 UTC); 12:01 é aceito")
    void fusoDaClinica() {
        cadastrados(ana, salaRx1, raioX);
        bancoGravaComId5();

        AgendamentoResponse resposta = service.agendar(
                new NovoAgendamentoRequest(1L, 1L, 1L, LocalDateTime.of(2027, 12, 1, 12, 1)));

        assertThat(resposta.status()).isEqualTo(StatusAgendamento.AGENDADO);
    }

    @Test
    @DisplayName("AG-09: paciente inexistente responde não encontrado dizendo qual")
    void pacienteInexistente() {
        when(pacientes.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(99L, 1L, 1L, dia10(8, 30))))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Paciente 99 não encontrado");
    }

    @Test
    @DisplayName("AG-09: sala inexistente responde não encontrado dizendo qual")
    void salaInexistente() {
        when(pacientes.findById(1L)).thenReturn(Optional.of(ana));
        when(salas.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(1L, 99L, 1L, dia10(8, 30))))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Sala 99 não encontrada");
    }

    @Test
    @DisplayName("AG-09: tipo de exame inexistente responde não encontrado dizendo qual")
    void tipoDeExameInexistente() {
        when(pacientes.findById(1L)).thenReturn(Optional.of(ana));
        when(salas.findById(1L)).thenReturn(Optional.of(salaRx1));
        when(tiposExame.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(1L, 1L, 99L, dia10(8, 30))))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Tipo de exame 99 não encontrado");
    }

    @Test
    @DisplayName("AG-11: paciente e sala inexistentes, no passado: reporta o paciente primeiro")
    void naoEncontradoAntesDoResto() {
        when(pacientes.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(99L, 98L, 97L,
                LocalDateTime.of(2025, 1, 10, 8, 0))))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Paciente 99 não encontrado");
        verifyNoInteractions(salas, tiposExame, agendamentos);
    }

    @Test
    @DisplayName("AG-11: sala e tipo de exame inexistentes: reporta a sala primeiro")
    void salaAntesDoTipoDeExame() {
        when(pacientes.findById(1L)).thenReturn(Optional.of(ana));
        when(salas.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(1L, 99L, 99L, dia10(8, 30))))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Sala 99 não encontrada");
        verifyNoInteractions(tiposExame, agendamentos);
    }

    @Test
    @DisplayName("AG-11: conflito de sala vem antes do conflito de paciente")
    void conflitoDeSalaAntesDoPaciente() {
        cadastrados(ana, salaRx1, raioX);
        when(agendamentos.primeiroConflitoNaSala(1L, dia10(8, 0), dia10(8, 15)))
                .thenReturn(Optional.of(existente(ana, salaRx1, raioX, dia10(8, 0))));

        assertThatThrownBy(() -> service.agendar(new NovoAgendamentoRequest(1L, 1L, 1L, dia10(8, 0))))
                .hasMessage("A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15");
        verify(agendamentos, never()).primeiroConflitoDoPaciente(anyLong(), any(), any());
    }

    // ---------------------------------------------------------------- mudança de status (spec 04; plano 04, D2)

    /** Um agendamento da massa, no status pedido, levado até lá por transições válidas. */
    private Agendamento agendamentoDaMassa(Long id, StatusAgendamento status) {
        Agendamento agendamento = comId(Agendamento.agendar(ana, salaRx1, raioX, dia10(8, 0),
                LocalDateTime.now(RELOGIO)), id);
        if (status == StatusAgendamento.CONFIRMADO) {
            agendamento.mudarStatus(StatusAgendamento.CONFIRMADO, null);
        } else if (status == StatusAgendamento.CANCELADO) {
            agendamento.mudarStatus(StatusAgendamento.CANCELADO, "Paciente pediu para remarcar");
        }
        return agendamento;
    }

    @Test
    @DisplayName("ST-01: confirmar o agendamento 1 devolve id 1 e status CONFIRMADO, gravado com saveAndFlush")
    void confirmar() {
        Agendamento agendamento = agendamentoDaMassa(1L, StatusAgendamento.AGENDADO);
        when(agendamentos.findById(1L)).thenReturn(Optional.of(agendamento));
        List<StatusAgendamento> statusNaGravacao = new ArrayList<>();
        when(agendamentos.saveAndFlush(agendamento)).thenAnswer(chamada -> {
            statusNaGravacao.add(agendamento.getStatus());
            return agendamento;
        });

        AgendamentoResponse resposta = service.mudarStatus(1L,
                new MudarStatusRequest(StatusAgendamento.CONFIRMADO, null));

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.status()).isEqualTo(StatusAgendamento.CONFIRMADO);
        assertThat(resposta.motivoCancelamento()).isNull();
        assertThat(statusNaGravacao).as("gravado uma vez, já com o status novo").containsExactly(StatusAgendamento.CONFIRMADO);
    }

    @Test
    @DisplayName("ST-02: cancelar com motivo devolve o motivo na resposta")
    void cancelarComMotivo() {
        Agendamento agendamento = agendamentoDaMassa(3L, StatusAgendamento.AGENDADO);
        when(agendamentos.findById(3L)).thenReturn(Optional.of(agendamento));
        when(agendamentos.saveAndFlush(agendamento)).thenReturn(agendamento);

        AgendamentoResponse resposta = service.mudarStatus(3L,
                new MudarStatusRequest(StatusAgendamento.CANCELADO, "Paciente desistiu"));

        assertThat(resposta.status()).isEqualTo(StatusAgendamento.CANCELADO);
        assertThat(resposta.motivoCancelamento()).isEqualTo("Paciente desistiu");
    }

    @Test
    @DisplayName("ST-03: realizar o agendamento 2 (CONFIRMADO)")
    void realizarConfirmado() {
        Agendamento agendamento = agendamentoDaMassa(2L, StatusAgendamento.CONFIRMADO);
        when(agendamentos.findById(2L)).thenReturn(Optional.of(agendamento));
        when(agendamentos.saveAndFlush(agendamento)).thenReturn(agendamento);

        AgendamentoResponse resposta = service.mudarStatus(2L,
                new MudarStatusRequest(StatusAgendamento.REALIZADO, null));

        assertThat(resposta.status()).isEqualTo(StatusAgendamento.REALIZADO);
    }

    @Test
    @DisplayName("ST-04: cancelar o agendamento 2 (CONFIRMADO) com motivo")
    void cancelarConfirmado() {
        Agendamento agendamento = agendamentoDaMassa(2L, StatusAgendamento.CONFIRMADO);
        when(agendamentos.findById(2L)).thenReturn(Optional.of(agendamento));
        when(agendamentos.saveAndFlush(agendamento)).thenReturn(agendamento);

        AgendamentoResponse resposta = service.mudarStatus(2L,
                new MudarStatusRequest(StatusAgendamento.CANCELADO, "Equipamento em manutenção"));

        assertThat(resposta.status()).isEqualTo(StatusAgendamento.CANCELADO);
        assertThat(resposta.motivoCancelamento()).isEqualTo("Equipamento em manutenção");
    }

    @Test
    @DisplayName("ST-05: o agendamento 4 (CANCELADO) para CONFIRMADO é recusado e nada é gravado")
    void canceladoEFinal() {
        when(agendamentos.findById(4L)).thenReturn(Optional.of(agendamentoDaMassa(4L, StatusAgendamento.CANCELADO)));

        assertThatThrownBy(() -> service.mudarStatus(4L, new MudarStatusRequest(StatusAgendamento.CONFIRMADO, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("CANCELADO é um status final e não pode ser alterado");
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("ST-08: o agendamento 3 para CANCELADO sem motivo é recusado e nada é gravado")
    void cancelarSemMotivo() {
        when(agendamentos.findById(3L)).thenReturn(Optional.of(agendamentoDaMassa(3L, StatusAgendamento.AGENDADO)));

        assertThatThrownBy(() -> service.mudarStatus(3L, new MudarStatusRequest(StatusAgendamento.CANCELADO, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O cancelamento exige um motivo");
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("ST-11/ST-14: agendamento inexistente é não encontrado, antes das regras (CANCELADO sem motivo)")
    void naoEncontradoAntesDasRegras() {
        when(agendamentos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.mudarStatus(99L, new MudarStatusRequest(StatusAgendamento.CANCELADO, null)))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Agendamento 99 não encontrado");
        verify(agendamentos, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- agenda do dia (spec 05; plano 05, D2 a D5)

    @Test
    @DisplayName("AGD-06/AGD-09: consulta o dia de 00:00 a 00:00 do dia seguinte, com os filtros e a ordem início, id")
    void agendaDoDiaMontaAConsulta() {
        when(agendamentos.agendaDoDia(any(), any(), any(), any(), any())).thenReturn(Page.empty());

        service.agendaDoDia(LocalDate.of(2027, 12, 10), 1L, StatusAgendamento.AGENDADO, 2, 5);

        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(agendamentos).agendaDoDia(eq(dia10(0, 0)), eq(LocalDateTime.of(2027, 12, 11, 0, 0)),
                eq(1L), eq(StatusAgendamento.AGENDADO), pagina.capture());
        assertThat(pagina.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pagina.getValue().getPageSize()).isEqualTo(5);
        assertThat(pagina.getValue().getSort()).isEqualTo(Sort.by("inicio", "id"));
    }

    @Test
    @DisplayName("AGD-09: o último dia do ano vai até 00:00 de 1º de janeiro")
    void agendaNaViradaDoAno() {
        when(agendamentos.agendaDoDia(any(), any(), any(), any(), any())).thenReturn(Page.empty());

        service.agendaDoDia(LocalDate.of(2027, 12, 31), null, null, 0, 20);

        verify(agendamentos).agendaDoDia(eq(LocalDateTime.of(2027, 12, 31, 0, 0)), eq(LocalDateTime.of(2028, 1, 1, 0, 0)),
                eq(null), eq(null), any());
    }

    @Test
    @DisplayName("AGD-07: a resposta traz o conteúdo mapeado e pagina, tamanho, totalElementos e totalPaginas")
    void agendaDoDiaPaginada() {
        Agendamento agendamento = agendamentoDaMassa(3L, StatusAgendamento.AGENDADO);
        Pageable pedido = PageRequest.of(1, 2, Sort.by("inicio", "id"));
        when(agendamentos.agendaDoDia(any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(agendamento), pedido, 4));

        PaginaResponse<AgendamentoResponse> resposta = service.agendaDoDia(LocalDate.of(2027, 12, 10), null, null, 1, 2);

        assertThat(resposta.conteudo()).extracting(AgendamentoResponse::id).containsExactly(3L);
        assertThat(resposta.pagina()).isEqualTo(1);
        assertThat(resposta.tamanho()).isEqualTo(2);
        assertThat(resposta.totalElementos()).isEqualTo(4);
        assertThat(resposta.totalPaginas()).isEqualTo(2);
    }

    @Test
    @DisplayName("Plano 05, D4 (§6): deslocamento logo acima do maior int é dados inválidos, sem consultar")
    void deslocamentoAlemDoLimite() {
        int page = Integer.MAX_VALUE / 100 + 1;   // page × 100 = 2147483700, acima de 2147483647

        assertThatThrownBy(() -> service.agendaDoDia(LocalDate.of(2027, 12, 10), null, null, page, 100))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("A página pedida está além do limite.");
        verifyNoInteractions(agendamentos);
    }

    @Test
    @DisplayName("Plano 05, D4 (§6): deslocamento igual ao maior int ainda é consultado")
    void deslocamentoNoLimite() {
        when(agendamentos.agendaDoDia(any(), any(), any(), any(), any())).thenReturn(Page.empty());

        service.agendaDoDia(LocalDate.of(2027, 12, 10), null, null, Integer.MAX_VALUE, 1);

        verify(agendamentos).agendaDoDia(any(), any(), any(), any(), any());
    }
}
