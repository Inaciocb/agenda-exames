package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.AfterTransaction;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.AGENDADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CANCELADO;
import static br.com.desafio.agendaexames.agendamento.StatusAgendamento.CONFIRMADO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consulta da agenda do dia (spec 05; plano 05, D1 a D3) contra o PostgreSQL de verdade, partindo da massa:
 * dia 2027-12-10 — 1 (sala 1, 08:00, AGENDADO), 2 (sala 1, 08:15, CONFIRMADO), 4 (sala 1, 08:30, CANCELADO),
 * 3 (sala 2, 09:00, AGENDADO). Os testes que gravam usam a transação de teste (rollback) e devolvem a
 * sequência ao maior id no fim (plano 05, R2).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AgendaDoDiaRepositoryTest {

    private static final LocalDate DIA_10 = LocalDate.of(2027, 12, 10);
    private static final LocalDateTime AGORA = LocalDateTime.of(2027, 12, 1, 0, 0);
    /** A ordem que o service monta (plano 05, D3). */
    private static final Sort ORDEM = Sort.by("inicio", "id");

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

    private Page<Agendamento> agenda(LocalDate dia, Long salaId, StatusAgendamento status, int page, int size) {
        return repository.agendaDoDia(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay(), salaId, status,
                PageRequest.of(page, size, ORDEM));
    }

    private static Long[] ids(Page<Agendamento> pagina) {
        return pagina.getContent().stream().map(Agendamento::getId).toArray(Long[]::new);
    }

    private Agendamento gravar(long pacienteId, long salaId, LocalDateTime inicio) {
        return repository.saveAndFlush(Agendamento.agendar(em.find(Paciente.class, pacienteId),
                em.find(Sala.class, salaId), em.find(TipoExame.class, 1L), inicio, AGORA));
    }

    @Test
    @DisplayName("AGD-01/AGD-02: Sala RX 1 no dia 10 traz 1, 2 e 4, nessa ordem; o cancelado vem com o motivo")
    void agendaDaSala() {
        Page<Agendamento> pagina = agenda(DIA_10, 1L, null, 0, 20);

        assertThat(ids(pagina)).containsExactly(1L, 2L, 4L);
        assertThat(pagina.getTotalElements()).isEqualTo(3);
        assertThat(pagina.getTotalPages()).isEqualTo(1);
        Agendamento cancelado = pagina.getContent().get(2);
        assertThat(cancelado.getStatus()).isEqualTo(CANCELADO);
        assertThat(cancelado.getMotivoCancelamento()).isEqualTo("Paciente pediu para remarcar");
    }

    @Test
    @DisplayName("Plano 05, D1: paciente, sala e tipo de exame vêm carregados na mesma consulta (join fetch, plano 05, D1)")
    void associacoesCarregadas() {
        Agendamento primeiro = agenda(DIA_10, 1L, null, 0, 20).getContent().get(0);
        em.clear();

        assertThat(primeiro.getPaciente().getNome()).isEqualTo("Ana Paula Rocha");
        assertThat(primeiro.getSala().getNome()).isEqualTo("Sala RX 1");
        assertThat(primeiro.getTipoExame().getNome()).isEqualTo("Raio-X de tórax");
    }

    @Test
    @DisplayName("AGD-03: filtro por status AGENDADO traz 1 e 3, ordenados pelo início")
    void filtroPorStatus() {
        Page<Agendamento> pagina = agenda(DIA_10, null, AGENDADO, 0, 20);

        assertThat(ids(pagina)).containsExactly(1L, 3L);
        assertThat(pagina.getTotalElements()).as("a contagem aplica o mesmo filtro").isEqualTo(2);
    }

    @Test
    @DisplayName("AGD-04: sala 1 e status CONFIRMADO trazem só o 2")
    void filtrosCombinados() {
        Page<Agendamento> pagina = agenda(DIA_10, 1L, CONFIRMADO, 0, 20);

        assertThat(ids(pagina)).containsExactly(2L);
        assertThat(pagina.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("AGD-05: sem filtros opcionais, os quatro do dia em ordem de início: 1, 2, 4, 3")
    void semFiltros() {
        assertThat(ids(agenda(DIA_10, null, null, 0, 20))).containsExactly(1L, 2L, 4L, 3L);
    }

    @Test
    @DisplayName("AGD-07: size 2, page 1 traz o 3º e o 4º (4 e 3), com 4 no total e 2 páginas")
    void paginacao() {
        Page<Agendamento> pagina = agenda(DIA_10, null, null, 1, 2);

        assertThat(ids(pagina)).containsExactly(4L, 3L);
        assertThat(pagina.getNumber()).isEqualTo(1);
        assertThat(pagina.getSize()).isEqualTo(2);
        assertThat(pagina.getTotalElements()).isEqualTo(4);
        assertThat(pagina.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("AGD-07: página depois da última vem vazia, com os totais certos")
    void paginaDepoisDaUltima() {
        Page<Agendamento> pagina = agenda(DIA_10, null, null, 5, 2);

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isEqualTo(4);
    }

    @Test
    @DisplayName("AGD-06: mesmo início em salas diferentes: desempate pelo id, e as páginas de 1 não repetem nem pulam")
    void desempatePeloId() {
        LocalDate dia12 = LocalDate.of(2027, 12, 12);
        Long primeiro = gravar(1L, 3L, dia12.atTime(10, 0)).getId();
        Long segundo = gravar(2L, 2L, dia12.atTime(10, 0)).getId();
        // Um UPDATE cria uma versão nova da linha do primeiro, depois da do segundo: a ordem física fica
        // contrária à dos ids. Sem o desempate pelo id, o banco tenderia a devolver o segundo antes.
        em.clear();
        jdbc.update("UPDATE agendamento SET inicio = inicio WHERE id = ?", primeiro);

        assertThat(ids(agenda(dia12, null, null, 0, 1))).containsExactly(primeiro);
        assertThat(ids(agenda(dia12, null, null, 1, 1))).containsExactly(segundo);
    }

    @Test
    @DisplayName("AGD-09: o dia vai de 00:00 (inclusive) a 00:00 do dia seguinte (exclusive)")
    void limitesDoDia() {
        Long noFimDoDia11 = gravar(4L, 3L, LocalDateTime.of(2027, 12, 11, 23, 50)).getId();
        Long naVirada = gravar(1L, 2L, LocalDateTime.of(2027, 12, 12, 0, 0)).getId();

        assertThat(ids(agenda(LocalDate.of(2027, 12, 11), null, null, 0, 20))).containsExactly(noFimDoDia11);
        assertThat(ids(agenda(LocalDate.of(2027, 12, 12), null, null, 0, 20))).containsExactly(naVirada);
    }

    @Test
    @DisplayName("AGD-10: dia sem agendamentos traz lista vazia e total 0")
    void diaSemAgendamentos() {
        Page<Agendamento> pagina = agenda(LocalDate.of(2027, 12, 20), null, null, 0, 20);

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("AGD-12: sala inexistente no filtro traz lista vazia")
    void salaInexistente() {
        Page<Agendamento> pagina = agenda(DIA_10, 99L, null, 0, 20);

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isZero();
    }
}
