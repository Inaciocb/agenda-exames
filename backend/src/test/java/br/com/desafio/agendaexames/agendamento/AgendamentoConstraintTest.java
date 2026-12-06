package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.erro.NomeDaConstraint;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.AfterTransaction;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * AG-12 e ordenação do D4 (plano 03) contra o PostgreSQL de verdade. Este teste grava, por fora do service:
 * - um conflito, que as constraints EXCLUDE da V1 recusam com o nome ex_agendamento_*, que o TratadorDeErros traduz;
 * - um agendamento que começa mais cedo que um existente, para provar o "order by inicio" da consulta.
 * O rollback desfaz as linhas, mas não o nextval do IDENTITY: depois de cada teste a sequência volta ao maior id (R2).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AgendamentoConstraintTest {

    /** Antes de qualquer horário da massa: a fábrica aceita os horários de 2027-12-10. */
    private static final LocalDateTime AGORA = LocalDateTime.of(2027, 12, 1, 0, 0);

    @Autowired
    private AgendamentoRepository repository;

    @Autowired
    private EntityManager em;

    @Autowired
    private JdbcTemplate jdbc;

    @AfterTransaction
    void reiniciarSequencia() {
        jdbc.execute("SELECT setval(pg_get_serial_sequence('agendamento', 'id'), (SELECT max(id) FROM agendamento))");
    }

    private Agendamento novo(long pacienteId, long salaId, int hora, int minuto) {
        return Agendamento.agendar(em.find(Paciente.class, pacienteId), em.find(Sala.class, salaId),
                em.find(TipoExame.class, 1L), LocalDateTime.of(2027, 12, 10, hora, minuto), AGORA);
    }

    /** O mesmo caminho do TratadorDeErros: NomeDaConstraint.de lê o nome da exceção (plano 03, R1). */
    private static String constraintVioladaAoGravar(Runnable gravacao) {
        DataIntegrityViolationException erro = catchThrowableOfType(DataIntegrityViolationException.class, gravacao::run);
        assertThat(erro).as("o banco deveria recusar a gravação").isNotNull();
        return NomeDaConstraint.de(erro);
    }

    @Test
    @DisplayName("AG-12: conflito de sala gravado por fora do service é recusado por ex_agendamento_sala")
    void conflitoDeSalaRecusadoPeloBanco() {
        // paciente 4 está livre às 08:05; a Sala RX 1 tem 08:00–08:15
        String constraint = constraintVioladaAoGravar(() -> repository.saveAndFlush(novo(4, 1, 8, 5)));

        assertThat(constraint).isEqualTo("ex_agendamento_sala");
    }

    @Test
    @DisplayName("AG-12: conflito de paciente gravado por fora do service é recusado por ex_agendamento_paciente")
    void conflitoDePacienteRecusadoPeloBanco() {
        // a Sala TC 1 está livre às 09:10; o paciente 3 tem 09:00–09:30 na Sala US 1
        String constraint = constraintVioladaAoGravar(() -> repository.saveAndFlush(novo(3, 3, 9, 10)));

        assertThat(constraint).isEqualTo("ex_agendamento_paciente");
    }

    @Test
    @DisplayName("AG-02: a consulta cita o conflito que começa mais cedo, mesmo gravado depois (D4)")
    void conflitoQueComecaMaisCedoMesmoGravadoDepois() {
        // 07:45–08:00 encosta no 08:00–08:15 (id 1) sem conflitar; gravado depois dele
        Agendamento maisCedo = repository.saveAndFlush(novo(4, 1, 7, 45));

        var conflito = repository.primeiroConflitoNaSala(1L,
                LocalDateTime.of(2027, 12, 10, 7, 50), LocalDateTime.of(2027, 12, 10, 8, 10));

        assertThat(maisCedo.getId()).as("gravado depois da massa").isGreaterThan(4L);
        assertThat(conflito).map(Agendamento::getId).contains(maisCedo.getId());
    }
}
