package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.PacienteResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.SalaResumo;
import br.com.desafio.agendaexames.agendamento.AgendamentoResponse.TipoExameResumo;
import br.com.desafio.agendaexames.comum.erro.ConflitoException;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Cadastro de agendamento (spec 03; plano 03, D1 a D6). Mockito nos repositórios, mapper real e Clock fixo.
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
}
