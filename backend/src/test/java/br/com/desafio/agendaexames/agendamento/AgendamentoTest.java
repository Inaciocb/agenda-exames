package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.erro.RegraDeNegocioException;
import br.com.desafio.agendaexames.paciente.Cpf;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.AGENDADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CANCELADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CONFIRMADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.REALIZADO;

/** Fábrica Agendamento.agendar (spec 03) e máquina de estados mudarStatus (spec 04). JUnit puro, sem Spring nem banco. */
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

    // ---------------------------------------------------------------- máquina de estados (spec 04; plano 04, D2 e D3)

    @Nested
    class MudarStatus {

        /** Um agendamento novo levado até o status pedido por transições válidas. */
        private Agendamento em(StatusAgendamento status) {
            Agendamento agendamento = Agendamento.agendar(carla, salaRx1, raioX,
                    LocalDateTime.of(2027, 12, 10, 8, 30), AGORA);
            switch (status) {
                case AGENDADO -> { }
                case CONFIRMADO -> agendamento.mudarStatus(CONFIRMADO, null);
                case REALIZADO -> {
                    agendamento.mudarStatus(CONFIRMADO, null);
                    agendamento.mudarStatus(REALIZADO, null);
                }
                case CANCELADO -> agendamento.mudarStatus(CANCELADO, "Paciente pediu para remarcar");
            }
            return agendamento;
        }

        @Test
        @DisplayName("ST-01: AGENDADO → CONFIRMADO, sem motivo")
        void confirmar() {
            Agendamento agendamento = em(AGENDADO);

            agendamento.mudarStatus(CONFIRMADO, null);

            assertThat(agendamento.getStatus()).isEqualTo(CONFIRMADO);
            assertThat(agendamento.getMotivoCancelamento()).isNull();
        }

        @Test
        @DisplayName("ST-02: AGENDADO → CANCELADO guarda o motivo, sem os espaços das pontas (D3)")
        void cancelarAgendado() {
            Agendamento agendamento = em(AGENDADO);

            agendamento.mudarStatus(CANCELADO, "  Paciente desistiu ");

            assertThat(agendamento.getStatus()).isEqualTo(CANCELADO);
            assertThat(agendamento.getMotivoCancelamento()).isEqualTo("Paciente desistiu");
        }

        @Test
        @DisplayName("ST-03: CONFIRMADO → REALIZADO")
        void realizarConfirmado() {
            Agendamento agendamento = em(CONFIRMADO);

            agendamento.mudarStatus(REALIZADO, null);

            assertThat(agendamento.getStatus()).isEqualTo(REALIZADO);
        }

        @Test
        @DisplayName("ST-04: CONFIRMADO → CANCELADO com motivo")
        void cancelarConfirmado() {
            Agendamento agendamento = em(CONFIRMADO);

            agendamento.mudarStatus(CANCELADO, "Equipamento em manutenção");

            assertThat(agendamento.getStatus()).isEqualTo(CANCELADO);
            assertThat(agendamento.getMotivoCancelamento()).isEqualTo("Equipamento em manutenção");
        }

        @ParameterizedTest(name = "CANCELADO → {0}")
        @EnumSource(StatusAgendamento.class)
        @DisplayName("ST-05: CANCELADO é final para qualquer destino, e nada muda")
        void canceladoEFinal(StatusAgendamento destino) {
            Agendamento agendamento = em(CANCELADO);

            assertThatThrownBy(() -> agendamento.mudarStatus(destino, "motivo"))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("CANCELADO é um status final e não pode ser alterado");
            assertThat(agendamento.getStatus()).isEqualTo(CANCELADO);
            assertThat(agendamento.getMotivoCancelamento()).isEqualTo("Paciente pediu para remarcar");
        }

        @ParameterizedTest(name = "REALIZADO → {0}")
        @EnumSource(StatusAgendamento.class)
        @DisplayName("ST-06: REALIZADO é final para qualquer destino")
        void realizadoEFinal(StatusAgendamento destino) {
            Agendamento agendamento = em(REALIZADO);

            assertThatThrownBy(() -> agendamento.mudarStatus(destino, null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("REALIZADO é um status final e não pode ser alterado");
            assertThat(agendamento.getStatus()).isEqualTo(REALIZADO);
        }

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource(delimiter = '|', value = {
                "AGENDADO   | REALIZADO | Transição de AGENDADO para REALIZADO não permitida. Permitidas: CONFIRMADO, CANCELADO",
                "AGENDADO   | AGENDADO  | Transição de AGENDADO para AGENDADO não permitida. Permitidas: CONFIRMADO, CANCELADO",
                "CONFIRMADO | AGENDADO  | Transição de CONFIRMADO para AGENDADO não permitida. Permitidas: REALIZADO, CANCELADO",
                "CONFIRMADO | CONFIRMADO| Transição de CONFIRMADO para CONFIRMADO não permitida. Permitidas: REALIZADO, CANCELADO"})
        @DisplayName("ST-07/ST-10: transição fora da tabela (inclusive para o mesmo status) diz a recusada e as permitidas")
        void transicaoNaoPermitida(StatusAgendamento atual, StatusAgendamento destino, String mensagem) {
            Agendamento agendamento = em(atual);

            assertThatThrownBy(() -> agendamento.mudarStatus(destino, null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage(mensagem);
            assertThat(agendamento.getStatus()).isEqualTo(atual);
        }

        @ParameterizedTest(name = "motivo [{0}]")
        @NullSource
        @ValueSource(strings = {"", "   ", "\t\n"})
        @DisplayName("ST-08: cancelar sem motivo, com motivo vazio ou só espaços é recusado")
        void cancelarSemMotivo(String motivo) {
            Agendamento agendamento = em(AGENDADO);

            assertThatThrownBy(() -> agendamento.mudarStatus(CANCELADO, motivo))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("O cancelamento exige um motivo");
            assertThat(agendamento.getStatus()).isEqualTo(AGENDADO);
            assertThat(agendamento.getMotivoCancelamento()).isNull();
        }

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({"AGENDADO, CONFIRMADO", "CONFIRMADO, REALIZADO"})
        @DisplayName("ST-09: motivo preenchido fora do cancelamento é recusado")
        void motivoForaDoCancelamento(StatusAgendamento atual, StatusAgendamento destino) {
            Agendamento agendamento = em(atual);

            assertThatThrownBy(() -> agendamento.mudarStatus(destino, "Paciente desistiu"))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("O motivo só pode ser informado no cancelamento");
            assertThat(agendamento.getStatus()).isEqualTo(atual);
            assertThat(agendamento.getMotivoCancelamento()).isNull();
        }

        @ParameterizedTest(name = "motivo [{0}]")
        @ValueSource(strings = {"", "   "})
        @DisplayName("ST-09: motivo vazio ou só espaços fora do cancelamento conta como ausente e grava null (D3)")
        void motivoVazioForaDoCancelamento(String motivo) {
            Agendamento agendamento = em(AGENDADO);

            agendamento.mudarStatus(CONFIRMADO, motivo);

            assertThat(agendamento.getStatus()).isEqualTo(CONFIRMADO);
            assertThat(agendamento.getMotivoCancelamento()).isNull();
        }

        @Test
        @DisplayName("ST-14: CANCELADO → CANCELADO sem motivo reporta o status final, não o motivo")
        void finalAntesDeMotivo() {
            assertThatThrownBy(() -> em(CANCELADO).mudarStatus(CANCELADO, null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("CANCELADO é um status final e não pode ser alterado");
        }

        @Test
        @DisplayName("ST-14: REALIZADO → CONFIRMADO com motivo reporta o status final")
        void finalAntesDeTransicaoEMotivo() {
            assertThatThrownBy(() -> em(REALIZADO).mudarStatus(CONFIRMADO, "motivo"))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("REALIZADO é um status final e não pode ser alterado");
        }

        @Test
        @DisplayName("ST-14: AGENDADO → REALIZADO com motivo reporta a transição, não o motivo")
        void transicaoAntesDeMotivo() {
            assertThatThrownBy(() -> em(AGENDADO).mudarStatus(REALIZADO, "motivo"))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageStartingWith("Transição de AGENDADO para REALIZADO não permitida");
        }
    }
}
