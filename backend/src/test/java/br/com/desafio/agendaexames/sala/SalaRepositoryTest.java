package br.com.desafio.agendaexames.sala;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consulta de unicidade do nome da sala contra o PostgreSQL de verdade (plano 01, D12 e R2).
 * Usa o banco de desenvolvimento com a massa inicial (a "Sala RX 1" existe) e só lê: gravar, mesmo
 * com rollback, gastaria um id da sequência de sala, porque o PostgreSQL não devolve o id no rollback.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SalaRepositoryTest {

    @Autowired
    private SalaRepository repository;

    @Test
    @DisplayName("SAL-06/D12: a consulta acha a sala ignorando maiúsculas e minúsculas")
    void achaIgnorandoMaiusculas() {
        assertThat(repository.existeComNome("Sala RX 1")).isTrue();
        assertThat(repository.existeComNome("sala rx 1")).isTrue();
        assertThat(repository.existeComNome("SALA RX 1")).isTrue();
    }

    @Test
    @DisplayName("SAL-05/D12: nome que não existe não é encontrado")
    void naoAchaNomeNovo() {
        // Nome que ninguém cadastraria à mão: o banco de desenvolvimento também é usado pela API em execução.
        assertThat(repository.existeComNome("Sala Inexistente Do Teste De Repositorio")).isFalse();
    }
}
