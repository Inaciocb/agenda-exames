package br.com.desafio.agendaexames.sala;

import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de criação da sala (spec 02; plano 01, D9 e D10). JUnit puro. */
class SalaTest {

    @Test
    @DisplayName("SAL-01: sala criada com ativa = true guarda o nome e fica ativa")
    void salaAtiva() {
        Sala sala = Sala.nova("Sala RM 1", true);

        assertThat(sala.getId()).isNull(); // o id vem do banco, ao gravar
        assertThat(sala.getNome()).isEqualTo("Sala RM 1");
        assertThat(sala.isAtiva()).isTrue();
    }

    @Test
    @DisplayName("SAL-02: sala sem 'ativa' informado nasce ativa")
    void ativaPorPadrao() {
        assertThat(Sala.nova("Sala RM 1", null).isAtiva()).isTrue();
    }

    @Test
    @DisplayName("SAL-03: sala com ativa = false nasce inativa")
    void salaInativa() {
        assertThat(Sala.nova("Sala RM 1", false).isAtiva()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {" Sala RM 1 ", "  Sala RM 1", "Sala RM 1   ", "\tSala RM 1\n"})
    @DisplayName("SAL-06: o nome é salvo sem os espaços das pontas")
    void nomeSemEspacosNasPontas(String nome) {
        assertThat(Sala.nova(nome, true).getNome()).isEqualTo("Sala RM 1");
    }

    @Test
    @DisplayName("SAL-06: espaço no meio do nome é mantido")
    void espacoNoMeioMantido() {
        assertThat(Sala.nova("Sala  RM 1", true).getNome()).isEqualTo("Sala  RM 1");
    }

    @Test
    @DisplayName("SAL-04: nome que fica vazio depois de tirar os espaços é recusado")
    void nomeVazioDepoisDoStrip() {
        // U+2003 é um espaço Unicode que o @NotBlank deixa passar, mas o strip() remove.
        assertThatThrownBy(() -> Sala.nova(" ", true))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("O nome da sala é obrigatório");
    }
}
