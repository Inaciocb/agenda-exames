package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de criação do paciente (spec 01, PAC-09; plano 01, D6 e D10). JUnit puro. */
class PacienteTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 5);
    private static final Cpf CPF = Cpf.de("905.127.386-02");

    @Test
    @DisplayName("PAC-09: nascimento no futuro é recusado")
    void nascimentoNoFuturo() {
        assertThatThrownBy(() -> Paciente.novo("Elisa Martins Costa", CPF, HOJE.plusDays(1), null, null, HOJE))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("A data de nascimento não pode estar no futuro");
    }

    @Test
    @DisplayName("PAC-09: nascimento hoje é aceito")
    void nascimentoHoje() {
        Paciente paciente = Paciente.novo("Elisa Martins Costa", CPF, HOJE, null, null, HOJE);

        assertThat(paciente.getDataNascimento()).isEqualTo(HOJE);
    }

    @Test
    @DisplayName("PAC-01: o paciente criado guarda os dados e o CPF só com números")
    void guardaOsDados() {
        Paciente paciente = Paciente.novo("Elisa Martins Costa", CPF, LocalDate.of(1990, 5, 5),
                "(11) 90000-0005", null, HOJE);

        assertThat(paciente.getId()).isNull(); // o id vem do banco, ao gravar
        assertThat(paciente.getNome()).isEqualTo("Elisa Martins Costa");
        assertThat(paciente.getCpf()).isEqualTo("90512738602");
        assertThat(paciente.getDataNascimento()).isEqualTo(LocalDate.of(1990, 5, 5));
        assertThat(paciente.getTelefone()).isEqualTo("(11) 90000-0005");
        assertThat(paciente.getEmail()).isNull();
    }
}
