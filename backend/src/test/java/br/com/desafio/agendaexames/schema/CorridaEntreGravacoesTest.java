package br.com.desafio.agendaexames.schema;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MD-04/AG-12: duas gravações sobrepostas ao mesmo tempo, cada uma na sua conexão (plano 00, D7.2).
 * O banco precisa decidir entre duas transações de verdade, por isso este teste não roda na transação
 * desfeita do @JdbcTest (NOT_SUPPORTED): a gravação aceita é confirmada e apagada no @AfterEach.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(BancoDeTesteConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CorridaEntreGravacoesTest {

    // Os dois na Sala TC 1 (3), num horário livre na massa inicial: 12:00-12:20 e 12:10-12:30 se sobrepõem.
    private static final String GRAVACAO_A = """
            insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
            values (2, 3, 3, '2027-12-10 12:00', '2027-12-10 12:20', 'AGENDADO') returning id""";
    private static final String GRAVACAO_B = """
            insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
            values (3, 3, 3, '2027-12-10 12:10', '2027-12-10 12:30', 'AGENDADO') returning id""";

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    private Long idConfirmado;

    @AfterEach
    void apagarOQueFoiConfirmado() {
        if (idConfirmado != null) {
            jdbc.update("delete from agendamento where id = ?", idConfirmado);
        }
    }

    @Test
    @DisplayName("MD-04/AG-12: duas gravações simultâneas sobrepostas na mesma sala: só a primeira é aceita")
    void soUmaGravacaoEAceita() throws Exception {
        try (Connection conexaoA = dataSource.getConnection(); Connection conexaoB = dataSource.getConnection()) {
            conexaoA.setAutoCommit(false);
            conexaoB.setAutoCommit(false);

            // A grava e ainda não confirmou.
            long idA = gravar(conexaoA, GRAVACAO_A);

            // B tenta gravar o horário sobreposto em outra thread, porque o banco vai fazê-la esperar por A.
            CompletableFuture<Long> gravacaoB = CompletableFuture.supplyAsync(() -> gravar(conexaoB, GRAVACAO_B));
            Thread.sleep(500);
            // B não pode ter terminado enquanto A está aberta. (Numa máquina muito lenta, B pode nem ter chegado
            // ao banco; o teste continua certo, só sem concorrência de verdade. Plano 00, A8.)
            assertThat(gravacaoB).as("B não pode terminar antes de A confirmar").isNotDone();

            // A confirma; só então o banco decide B, e recusa.
            conexaoA.commit();
            idConfirmado = idA;

            // Espera no máximo 5 s pelo resultado de B: se o desenho estiver errado, falha em vez de travar.
            assertThatThrownBy(() -> gravacaoB.get(5, TimeUnit.SECONDS))
                    .rootCause()
                    .hasMessageContaining("\"ex_agendamento_sala\"");
            conexaoB.rollback();
        }
    }

    /** Executa o insert na conexão dada e devolve o id gravado. */
    private static long gravar(Connection conexao, String sql) {
        try (Statement comando = conexao.createStatement(); ResultSet resultado = comando.executeQuery(sql)) {
            resultado.next();
            return resultado.getLong("id");
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
