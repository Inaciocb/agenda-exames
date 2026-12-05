package br.com.desafio.agendaexames.agendamento;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consultas de conflito (plano 03, D4) contra o PostgreSQL de verdade, partindo da massa inicial:
 * - sala 1: 08:00–08:15 AGENDADO (id 1), 08:15–08:30 CONFIRMADO (id 2), 08:30–08:45 CANCELADO (id 4);
 * - sala 2: 09:00–09:30 AGENDADO, paciente 3 (id 3).
 * Só lê: gravar gastaria ids da sequência mesmo com rollback (plano 03, R2).
 *
 * Limitação: na massa, o agendamento que começa mais cedo também foi o primeiro gravado, então o teste
 * "vem o que começa mais cedo" passaria mesmo sem o "order by". A ordenação é provada no
 * AgendamentoConstraintTest (T6), que grava um conflito fora de ordem e reinicia a sequência no fim.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AgendamentoRepositoryTest {

    private static final long SALA_RX_1 = 1L;
    private static final long SALA_US_1 = 2L;

    @Autowired
    private AgendamentoRepository repository;

    private static LocalDateTime dia10(int hora, int minuto) {
        return LocalDateTime.of(2027, 12, 10, hora, minuto);
    }

    private static Optional<Long> id(Optional<Agendamento> conflito) {
        return conflito.map(Agendamento::getId);
    }

    @Test
    @DisplayName("AG-02: 08:10–08:25 na Sala RX 1 colide com 08:00–08:15 e 08:15–08:30; vem o que começa mais cedo")
    void conflitoDeSalaCitaOMaisCedo() {
        Optional<Agendamento> conflito = repository.primeiroConflitoNaSala(SALA_RX_1, dia10(8, 10), dia10(8, 25));

        assertThat(id(conflito)).contains(1L);
        assertThat(conflito.get().getInicio()).isEqualTo(dia10(8, 0));
        assertThat(conflito.get().getFim()).isEqualTo(dia10(8, 15));
    }

    @Test
    @DisplayName("AG-02: todas as formas de sobreposição com 09:00–09:30 na Sala US 1 são conflito")
    void formasDeSobreposicaoNaSala() {
        // existente contém o novo; novo contém o existente; novo começa antes e termina dentro; idêntico
        assertThat(id(repository.primeiroConflitoNaSala(SALA_US_1, dia10(9, 10), dia10(9, 20)))).contains(3L);
        assertThat(id(repository.primeiroConflitoNaSala(SALA_US_1, dia10(8, 50), dia10(9, 40)))).contains(3L);
        assertThat(id(repository.primeiroConflitoNaSala(SALA_US_1, dia10(8, 50), dia10(9, 10)))).contains(3L);
        assertThat(id(repository.primeiroConflitoNaSala(SALA_US_1, dia10(9, 0), dia10(9, 30)))).contains(3L);
    }

    @Test
    @DisplayName("AG-02: agendamento CONFIRMADO também ocupa a sala")
    void confirmadoOcupaASala() {
        assertThat(id(repository.primeiroConflitoNaSala(SALA_RX_1, dia10(8, 20), dia10(8, 35)))).contains(2L);
    }

    @Test
    @DisplayName("AG-03: encostar não é conflito (08:30–09:00 e 09:30–09:45 na Sala US 1, que tem 09:00–09:30)")
    void encostarNaoConflita() {
        assertThat(repository.primeiroConflitoNaSala(SALA_US_1, dia10(8, 30), dia10(9, 0))).isEmpty();
        assertThat(repository.primeiroConflitoNaSala(SALA_US_1, dia10(9, 30), dia10(9, 45))).isEmpty();
    }

    @Test
    @DisplayName("AG-04: o agendamento CANCELADO de 08:30–08:45 não ocupa a Sala RX 1")
    void canceladoNaoOcupaASala() {
        assertThat(repository.primeiroConflitoNaSala(SALA_RX_1, dia10(8, 30), dia10(8, 45))).isEmpty();
    }

    @Test
    @DisplayName("AG-05: a paciente 3 tem exame 09:00–09:30; 09:20–09:40 em qualquer sala colide")
    void conflitoDoPaciente() {
        Optional<Agendamento> conflito = repository.primeiroConflitoDoPaciente(3L, dia10(9, 20), dia10(9, 40));

        assertThat(id(conflito)).contains(3L);
    }

    @Test
    @DisplayName("AG-05: para o paciente, novo que contém o existente ou está contido nele também é conflito")
    void formasDeSobreposicaoDoPaciente() {
        assertThat(id(repository.primeiroConflitoDoPaciente(3L, dia10(8, 50), dia10(9, 40)))).contains(3L);
        assertThat(id(repository.primeiroConflitoDoPaciente(3L, dia10(9, 10), dia10(9, 20)))).contains(3L);
        assertThat(id(repository.primeiroConflitoDoPaciente(3L, dia10(8, 50), dia10(9, 10)))).contains(3L);
    }

    @Test
    @DisplayName("AG-05: encostar também não é conflito para o paciente")
    void encostarNaoConflitaParaOPaciente() {
        assertThat(repository.primeiroConflitoDoPaciente(3L, dia10(9, 30), dia10(9, 45))).isEmpty();
    }

    @Test
    @DisplayName("AG-06: o paciente 4 só tem um agendamento CANCELADO (08:30–08:45), que não o ocupa")
    void canceladoNaoOcupaOPaciente() {
        assertThat(repository.primeiroConflitoDoPaciente(4L, dia10(8, 30), dia10(9, 0))).isEmpty();
    }
}
