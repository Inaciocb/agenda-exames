package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.erro.RegraDeNegocioException;
import br.com.desafio.agendaexames.paciente.Cpf;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fábrica Agendamento.agendar (spec 03; plano 03, D1 a D3). JUnit puro, sem Spring nem banco. */
class AgendamentoTest {

    /** "Agora" fixo dos testes: antes das datas da massa (2027-12-10). */
    private static final LocalDateTime AGORA = LocalDateTime.of(2027, 12, 1, 12, 0);

    private final Paciente carla = Paciente.novo("Carla Mendes Souza", Cpf.de("34281346058"),
            LocalDate.of(2001, 7, 23), null, null, LocalDate.of(2027, 12, 1));
    private final Sala salaRx1 = Sala.nova("Sala RX 1", true);
    private final Sala salaRx2Inativa = Sala.nova("Sala RX 2", false);
    private final TipoExame raioX = TipoExame.novo("Raio-X de tórax", 15);

    @Test
    @DisplayName("AG-01: o agendamento nasce AGENDADO, sem motivo, com fim = início + duração do tipo de exame")
    void agendamentoValido() {
        LocalDateTime inicio = LocalDateTime.of(2027, 12, 10, 8, 30);

        Agendamento agendamento = Agendamento.agendar(carla, salaRx1, raioX, inicio, AGORA);

        assertThat(agendamento.getId()).isNull();
        assertThat(agendamento.getPaciente()).isSameAs(carla);
        assertThat(agendamento.getSala()).isSameAs(salaRx1);
        assertThat(agendamento.getTipoExame()).isSameAs(raioX);
        assertThat(agendamento.getInicio()).isEqualTo(inicio);
        assertThat(agendamento.getFim()).isEqualTo(LocalDateTime.of(2027, 12, 10, 8, 45));
        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.AGENDADO);
        assertThat(agendamento.getMotivoCancelamento()).isNull();
    }

    @Test
    @DisplayName("AG-01: o fim usa a duração do tipo de exame (Ultrassom de 30 min às 08:30 termina às 09:00)")
    void fimVemDoTipoDeExame() {
        TipoExame ultrassom = TipoExame.novo("Ultrassom de abdome total", 30);

        Agendamento agendamento = Agendamento.agendar(carla, salaRx1, ultrassom,
                LocalDateTime.of(2027, 12, 10, 8, 30), AGORA);

        assertThat(agendamento.getFim()).isEqualTo(LocalDateTime.of(2027, 12, 10, 9, 0));
    }

    @Test
    @DisplayName("AG-08: início antes de agora é recusado")
    void noPassado() {
        LocalDateTime inicio = LocalDateTime.of(2025, 1, 10, 8, 0);

        assertThatThrownBy(() -> Agendamento.agendar(carla, salaRx1, raioX, inicio, AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é permitido agendar no passado");
    }

    @Test
    @DisplayName("AG-08: início igual a agora também é recusado (plano 03, D2)")
    void exatamenteAgora() {
        assertThatThrownBy(() -> Agendamento.agendar(carla, salaRx1, raioX, AGORA, AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é permitido agendar no passado");
    }

    @Test
    @DisplayName("AG-08: um minuto depois de agora é aceito")
    void logoDepoisDeAgora() {
        Agendamento agendamento = Agendamento.agendar(carla, salaRx1, raioX, AGORA.plusMinutes(1), AGORA);

        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.AGENDADO);
    }

    @Test
    @DisplayName("AG-07: sala inativa é recusada com o nome da sala na mensagem")
    void salaInativa() {
        LocalDateTime inicio = LocalDateTime.of(2027, 12, 10, 10, 0);

        assertThatThrownBy(() -> Agendamento.agendar(carla, salaRx2Inativa, raioX, inicio, AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A sala 'Sala RX 2' está inativa");
    }

    @Test
    @DisplayName("AG-11: no passado e em sala inativa, o passado é reportado primeiro")
    void passadoAntesDeSalaInativa() {
        LocalDateTime inicio = LocalDateTime.of(2025, 1, 10, 8, 0);

        assertThatThrownBy(() -> Agendamento.agendar(carla, salaRx2Inativa, raioX, inicio, AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é permitido agendar no passado");
    }
}
