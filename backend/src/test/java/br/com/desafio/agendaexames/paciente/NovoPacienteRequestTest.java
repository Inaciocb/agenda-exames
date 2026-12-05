package br.com.desafio.agendaexames.paciente;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Opcionais em branco viram null no construtor compacto, antes da validação (spec 01, PAC-10; plano 01, D8).
 * Usa o Bean Validation de verdade, sem Spring, para provar que o @Email já recebe null.
 */
class NovoPacienteRequestTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void criarValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void fecharValidador() {
        fabrica.close();
    }

    private static NovoPacienteRequest comOpcionais(String telefone, String email) {
        return new NovoPacienteRequest("Elisa Martins Costa", "905.127.386-02", LocalDate.of(1990, 5, 5),
                telefone, email);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t"})
    @DisplayName("PAC-10: telefone e e-mail em branco viram null")
    void emBrancoViraNulo(String emBranco) {
        NovoPacienteRequest request = comOpcionais(emBranco, emBranco);

        assertThat(request.telefone()).isNull();
        assertThat(request.email()).isNull();
    }

    @Test
    @DisplayName("PAC-10: e-mail só com espaços passa na validação, porque chega ao @Email como null")
    void emailSoComEspacosPassaNaValidacao() {
        Set<ConstraintViolation<NovoPacienteRequest>> violacoes = validador.validate(comOpcionais("  ", "  "));

        assertThat(violacoes).isEmpty();
    }

    @Test
    @DisplayName("PAC-10: telefone e e-mail informados são mantidos como vieram")
    void informadosSaoMantidos() {
        NovoPacienteRequest request = comOpcionais("(11) 90000-0005", "elisa@exemplo.com");

        assertThat(request.telefone()).isEqualTo("(11) 90000-0005");
        assertThat(request.email()).isEqualTo("elisa@exemplo.com");
    }

    @Test
    @DisplayName("PAC-10: e-mail sem formato válido é recusado")
    void emailInvalido() {
        Set<ConstraintViolation<NovoPacienteRequest>> violacoes = validador.validate(comOpcionais(null, "ana@"));

        assertThat(violacoes).extracting(v -> v.getPropertyPath().toString()).containsExactly("email");
    }
}
