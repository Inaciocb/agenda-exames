package br.com.desafio.agendaexames.schema;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MD-04 e MD-05: as constraints de exclusão (EXCLUDE) e a coluna fim, testadas com SQL puro (plano 00, D7).
 * Todos os horários são do dia 10/12/2027, o dia da massa inicial (V2):
 * <pre>
 * Sala RX 1 (1): 08:00-08:15 paciente 1 | 08:15-08:30 paciente 2 | 08:30-08:45 paciente 4 CANCELADO
 * Sala US 1 (2): 09:00-09:30 paciente 3
 * </pre>
 * Cada teste roda numa transação desfeita no final (@JdbcTest). A corrida entre duas gravações (AG-12)
 * precisa confirmar transações e por isso fica em outra classe, CorridaEntreGravacoesTest.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(BancoDeTesteConfig.class)
class AgendamentoNoBancoTest {

    @Autowired
    private JdbcTemplate jdbc;

    /** Grava um agendamento AGENDADO no dia 10/12/2027 e devolve quantas linhas foram gravadas. */
    private int agendar(long paciente, long sala, long tipoExame, String inicio, String fim) {
        return jdbc.update("""
                        insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
                        values (?, ?, ?, ?, ?, 'AGENDADO')""",
                paciente, sala, tipoExame,
                LocalDateTime.parse("2027-12-10T" + inicio), LocalDateTime.parse("2027-12-10T" + fim));
    }

    @Test
    @DisplayName("MD-04/AG-02: sobreposição na mesma sala é recusada")
    void sobreposicaoNaMesmaSala() {
        // 08:10-08:25 na Sala RX 1 colide com 08:00-08:15 (paciente 1) e 08:15-08:30 (paciente 2).
        assertThatThrownBy(() -> agendar(4, 1, 1, "08:10", "08:25"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("\"ex_agendamento_sala\"");
    }

    @Test
    @DisplayName("MD-04/AG-03: terminar quando o outro começa é aceito")
    void terminarQuandoOOutroComeca() {
        // Sala US 1: 08:30-09:00 termina exatamente quando o exame das 09:00 começa.
        assertThat(agendar(1, 2, 2, "08:30", "09:00")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-04/AG-03: começar quando o outro termina é aceito")
    void comecarQuandoOOutroTermina() {
        // Sala US 1: 09:30-09:45 começa exatamente quando o exame das 09:00 termina.
        assertThat(agendar(4, 2, 1, "09:30", "09:45")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-04/AG-03: o paciente pode começar um exame quando o anterior termina, em outra sala")
    void pacienteComecaQuandoOAnteriorTermina() {
        // A paciente 1 tem exame das 08:00 às 08:15 na Sala RX 1; aqui, 08:15-08:45 na Sala US 1, que está livre.
        assertThat(agendar(1, 2, 2, "08:15", "08:45")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-04/AG-04: agendamento cancelado não ocupa a sala")
    void canceladoNaoOcupaASala() {
        // 08:30-08:45 na Sala RX 1 é o horário do agendamento 4, que está CANCELADO.
        assertThat(agendar(3, 1, 1, "08:30", "08:45")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-04/AG-05: paciente em dois exames sobrepostos, em salas diferentes, é recusado")
    void pacienteEmDoisExamesAoMesmoTempo() {
        // A paciente 3 já tem exame das 09:00 às 09:30 na Sala US 1; aqui, 09:20 na Sala TC 1.
        assertThatThrownBy(() -> agendar(3, 3, 3, "09:20", "09:40"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("\"ex_agendamento_paciente\"");
    }

    @Test
    @DisplayName("MD-04/AG-06: agendamento cancelado não ocupa o paciente")
    void canceladoNaoOcupaOPaciente() {
        // O paciente 4 só tem o agendamento CANCELADO das 08:30-08:45; aqui, 08:30-09:00 em outra sala.
        assertThat(agendar(4, 2, 2, "08:30", "09:00")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-04/ST-13: cancelar libera o horário")
    void cancelarLiberaOHorario() {
        jdbc.update("update agendamento set status = 'CANCELADO', motivo_cancelamento = 'teste' where id = 1");

        // 08:00-08:15 na Sala RX 1 era do agendamento 1 (paciente 1), que acabou de ser cancelado.
        // Agendar o mesmo paciente na mesma sala prova que o horário ficou livre para os dois.
        assertThat(agendar(1, 1, 1, "08:00", "08:15")).isEqualTo(1);
    }

    @Test
    @DisplayName("MD-05: mudar a duração do tipo de exame não altera o fim de agendamentos existentes")
    void fimGravadoNaoMudaComADuracao() {
        // O agendamento 1 é um Raio-X de tórax (tipo 1, 15 minutos): 08:00-08:15.
        assertThat(jdbc.update("update tipo_exame set duracao_minutos = 30 where id = 1")).isEqualTo(1);

        LocalDateTime fim = jdbc.queryForObject("select fim from agendamento where id = 1", LocalDateTime.class);

        assertThat(fim).isEqualTo(LocalDateTime.parse("2027-12-10T08:15"));
    }
}
