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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MD-03: as constraints CHECK e UNIQUE da V1, testadas com SQL puro, sem passar pela aplicação (plano 00, D7).
 * Cada teste provoca no máximo uma violação: no PostgreSQL, depois de um erro, a transação não aceita
 * mais nenhum comando (D7.2). O @JdbcTest desfaz a transação de cada teste no final.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(BancoDeTesteConfig.class)
class ConstraintsTest {

    @Autowired
    private JdbcTemplate jdbc;

    /**
     * Confere que o banco recusou o comando pela constraint esperada. O nome vai entre aspas, como o
     * PostgreSQL o escreve na mensagem: sem elas, "ck_sala_nome" também casaria com "ck_sala_nome_sem_espacos".
     */
    private void deveRecusar(String sql, String constraint) {
        assertThatThrownBy(() -> jdbc.update(sql))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("\"" + constraint + "\"");
    }

    // ---------- Pacientes (Spec 01) ----------

    @Test
    @DisplayName("MD-03/PAC-02: CPF com máscara não cabe na coluna de 11 caracteres")
    void cpfComMascara() {
        // Não usa o deveRecusar: quem recusa é o tamanho da coluna (VARCHAR(11)), que não tem nome de constraint.
        assertThatThrownBy(() -> jdbc.update(
                "insert into paciente (nome, cpf, data_nascimento) values ('Teste', '168.995.350-09', '1990-01-01')"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character varying(11)");
    }

    @Test
    @DisplayName("MD-03/PAC-02: CPF com 11 caracteres que não são todos dígitos é recusado")
    void cpfComCaracterNaoNumerico() {
        deveRecusar("insert into paciente (nome, cpf, data_nascimento) values ('Teste', '168995350-9', '1990-01-01')",
                "ck_paciente_cpf_formato");
    }

    @Test
    @DisplayName("MD-03/PAC-07: CPF repetido é recusado")
    void cpfRepetido() {
        // 16899535009 é o CPF do paciente 2 da massa inicial (V2).
        deveRecusar("insert into paciente (nome, cpf, data_nascimento) values ('Teste', '16899535009', '1990-01-01')",
                "uk_paciente_cpf");
    }

    @Test
    @DisplayName("MD-03/PAC-08: nome de paciente só com espaços é recusado")
    void nomeDePacienteSoComEspacos() {
        deveRecusar("insert into paciente (nome, cpf, data_nascimento) values ('   ', '90512738602', '1990-01-01')",
                "ck_paciente_nome");
    }

    // ---------- Salas e tipos de exame (Spec 02) ----------

    @Test
    @DisplayName("MD-03/SAL-02: sala gravada sem informar 'ativa' nasce ativa")
    void salaNasceAtiva() {
        Boolean ativa = jdbc.queryForObject("insert into sala (nome) values ('Sala RM 1') returning ativa", Boolean.class);

        assertThat(ativa).isTrue();
    }

    @Test
    @DisplayName("MD-03/SAL-04: nome de sala vazio é recusado")
    void nomeDeSalaVazio() {
        deveRecusar("insert into sala (nome) values ('')", "ck_sala_nome");
    }

    @Test
    @DisplayName("MD-03/SAL-04: nome de sala só com espaços é recusado")
    void nomeDeSalaSoComEspacos() {
        // Este nome viola também a ck_sala_nome_sem_espacos; o PostgreSQL confere as CHECK em ordem
        // alfabética e reporta a ck_sala_nome primeiro.
        deveRecusar("insert into sala (nome) values ('   ')", "ck_sala_nome");
    }

    @Test
    @DisplayName("MD-03/SAL-06: nome de sala repetido com outra caixa é recusado")
    void nomeDeSalaRepetidoComOutraCaixa() {
        // "Sala RX 1" é a sala 1 da massa inicial (V2).
        deveRecusar("insert into sala (nome) values ('sala rx 1')", "uk_sala_nome");
    }

    @Test
    @DisplayName("MD-03/SAL-06: nome de sala com espaço no início é recusado")
    void nomeDeSalaComEspacoNoInicio() {
        deveRecusar("insert into sala (nome) values (' Sala RM 1')", "ck_sala_nome_sem_espacos");
    }

    @Test
    @DisplayName("MD-03/SAL-06: nome de sala com espaço no fim é recusado")
    void nomeDeSalaComEspacoNoFim() {
        deveRecusar("insert into sala (nome) values ('Sala RM 1 ')", "ck_sala_nome_sem_espacos");
    }

    @Test
    @DisplayName("MD-03/TEX-03: nome de tipo de exame vazio é recusado")
    void nomeDeTipoVazio() {
        deveRecusar("insert into tipo_exame (nome, duracao_minutos) values ('', 15)", "ck_tipo_exame_nome");
    }

    @Test
    @DisplayName("MD-03/TEX-03: nome de tipo de exame só com espaços é recusado")
    void nomeDeTipoSoComEspacos() {
        deveRecusar("insert into tipo_exame (nome, duracao_minutos) values ('   ', 15)", "ck_tipo_exame_nome");
    }

    @Test
    @DisplayName("MD-03/TEX-02: duração zero é recusada")
    void duracaoZero() {
        deveRecusar("insert into tipo_exame (nome, duracao_minutos) values ('Teste', 0)", "ck_tipo_exame_duracao");
    }

    @Test
    @DisplayName("MD-03/TEX-02: duração negativa é recusada")
    void duracaoNegativa() {
        deveRecusar("insert into tipo_exame (nome, duracao_minutos) values ('Teste', -5)", "ck_tipo_exame_duracao");
    }

    // ---------- Agendamentos: status, motivo e intervalo (Specs 03 e 04) ----------

    @Test
    @DisplayName("MD-03/ST-08: CANCELADO sem motivo é recusado")
    void canceladoSemMotivo() {
        // O agendamento 3 está AGENDADO na massa inicial (V2).
        deveRecusar("update agendamento set status = 'CANCELADO' where id = 3", "ck_agendamento_motivo");
    }

    @Test
    @DisplayName("MD-03/ST-08: CANCELADO com motivo só de espaços é recusado")
    void canceladoComMotivoSoDeEspacos() {
        // O agendamento 3 está AGENDADO na massa inicial (V2).
        deveRecusar("update agendamento set status = 'CANCELADO', motivo_cancelamento = '   ' where id = 3",
                "ck_agendamento_motivo");
    }

    @Test
    @DisplayName("MD-03/ST-09: motivo em agendamento que não está CANCELADO é recusado")
    void motivoForaDoCancelamento() {
        // O agendamento 1 está AGENDADO na massa inicial (V2).
        deveRecusar("update agendamento set motivo_cancelamento = 'x' where id = 1", "ck_agendamento_motivo");
    }

    @Test
    @DisplayName("MD-03: status fora dos quatro permitidos é recusado")
    void statusForaDaLista() {
        // O agendamento 1 está AGENDADO na massa inicial (V2), sem motivo: só a ck_agendamento_status pode recusar.
        deveRecusar("update agendamento set status = 'ADIADO' where id = 1", "ck_agendamento_status");
    }

    @Test
    @DisplayName("MD-03: fim antes do início é recusado")
    void fimAntesDoInicio() {
        // Paciente 1, sala 3 e tipo 1 existem na massa inicial (V2).
        deveRecusar("""
                insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
                values (1, 3, 1, '2027-12-10 10:15', '2027-12-10 10:00', 'AGENDADO')""",
                "ck_agendamento_intervalo");
    }

    @Test
    @DisplayName("MD-03: fim igual ao início é recusado")
    void fimIgualAoInicio() {
        // Paciente 1, sala 3 e tipo 1 existem na massa inicial (V2).
        deveRecusar("""
                insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
                values (1, 3, 1, '2027-12-10 10:15', '2027-12-10 10:15', 'AGENDADO')""",
                "ck_agendamento_intervalo");
    }
}
