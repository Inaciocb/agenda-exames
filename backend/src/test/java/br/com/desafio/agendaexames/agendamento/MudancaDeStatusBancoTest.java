package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.AGENDADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CANCELADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CONFIRMADO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MD-06 e ST-13 (plano 04, D4) contra o PostgreSQL de verdade, com transações que comitam.
 * Sem a transação de teste (NOT_SUPPORTED): a trava otimista só aparece quando uma transação comita antes da outra.
 * Grava só agendamentos criados aqui, em 2027-12-11 (a massa só usa 2027-12-10). No fim, apaga só os ids que
 * criou (nunca o que foi gravado à mão pela API) e devolve a sequência ao maior id (plano 04, R1).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MudancaDeStatusBancoTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2027, 12, 1, 0, 0);
    private static final LocalDateTime DIA_11_AS_10 = LocalDateTime.of(2027, 12, 11, 10, 0);

    @Autowired
    private AgendamentoRepository repository;

    @Autowired
    private EntityManager em;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transacoes;

    private TransactionTemplate transacao;
    private TransactionTemplate outraTransacao;
    private final List<Long> criados = new ArrayList<>();

    @BeforeEach
    void prepararTransacoes() {
        transacao = new TransactionTemplate(transacoes);
        outraTransacao = new TransactionTemplate(transacoes);
        outraTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @AfterEach
    void limpar() {
        criados.forEach(id -> jdbc.update("DELETE FROM agendamento WHERE id = ?", id));
        jdbc.execute("SELECT setval(pg_get_serial_sequence('agendamento', 'id'), (SELECT max(id) FROM agendamento))");
    }

    /** Grava e comita um agendamento novo na Sala TC 1 às 10:00 do dia 11. */
    private Long gravar(long pacienteId) {
        Long id = transacao.execute(status -> repository.saveAndFlush(Agendamento.agendar(
                em.find(Paciente.class, pacienteId), em.find(Sala.class, 3L), em.find(TipoExame.class, 1L),
                DIA_11_AS_10, AGORA)).getId());
        criados.add(id);
        return id;
    }

    @Test
    @DisplayName("MD-06: duas mudanças simultâneas no mesmo agendamento: a segunda é recusada, a primeira fica")
    void segundaMudancaSimultaneaERecusada() {
        Long id = gravar(4L);

        assertThatThrownBy(() -> transacao.executeWithoutResult(primeira -> {
            Agendamento lidoPelaPrimeira = repository.findById(id).orElseThrow();

            // Enquanto a primeira ainda não gravou, a segunda lê a mesma versão, muda e comita.
            outraTransacao.executeWithoutResult(segunda ->
                    repository.findById(id).orElseThrow().mudarStatus(CONFIRMADO, null));

            lidoPelaPrimeira.mudarStatus(CANCELADO, "Paciente desistiu");
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Agendamento gravado = transacao.execute(status -> repository.findById(id).orElseThrow());
        assertThat(gravado.getStatus()).isEqualTo(CONFIRMADO);
        assertThat(gravado.getMotivoCancelamento()).isNull();
        assertThat(gravado.getVersao()).isEqualTo(1L);
    }

    @Test
    @DisplayName("MD-06: mudanças em sequência não conflitam; a versão sobe a cada uma")
    void mudancasEmSequencia() {
        Long id = gravar(4L);

        transacao.executeWithoutResult(s -> repository.findById(id).orElseThrow().mudarStatus(CONFIRMADO, null));
        transacao.executeWithoutResult(s -> repository.findById(id).orElseThrow().mudarStatus(CANCELADO, "Remarcou"));

        Agendamento gravado = transacao.execute(status -> repository.findById(id).orElseThrow());
        assertThat(gravado.getStatus()).isEqualTo(CANCELADO);
        assertThat(gravado.getVersao()).isEqualTo(2L);
    }

    @Test
    @DisplayName("ST-13: cancelar libera o horário: outro exame na mesma sala e no mesmo horário passa a ser aceito pelo banco")
    void cancelarLiberaOHorario() {
        Long id = gravar(4L);
        StatusAgendamento antes = transacao.execute(s -> repository.findById(id).orElseThrow().getStatus());
        assertThat(antes).isEqualTo(AGENDADO);
        // Controle: enquanto está AGENDADO, o mesmo horário é recusado pelo banco.
        assertThatThrownBy(() -> gravar(4L)).isInstanceOf(DataIntegrityViolationException.class);

        transacao.executeWithoutResult(s ->
                repository.findById(id).orElseThrow().mudarStatus(CANCELADO, "Paciente desistiu"));

        // O mesmo paciente e a mesma sala, no mesmo horário: as duas constraints EXCLUDE ignoram o cancelado.
        assertThatCode(() -> gravar(4L)).doesNotThrowAnyException();
    }
}
