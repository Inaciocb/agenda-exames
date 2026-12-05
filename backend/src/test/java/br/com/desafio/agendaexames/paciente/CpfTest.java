package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Testes de domínio do CPF (spec 01: PAC-02 a PAC-06; plano 01, D5). JUnit puro, sem Spring. */
class CpfTest {

    /** Todo CPF recusado recebe a mesma mensagem, sem repetir o valor enviado (LGPD). */
    private static void deveRecusar(String valor) {
        assertThatThrownBy(() -> Cpf.de(valor))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("CPF inválido");
    }

    // ------------------------------------------------------------------ PAC-02

    @Test
    @DisplayName("PAC-02: CPF com máscara é guardado só com os 11 dígitos")
    void comMascaraGuardaSoDigitos() {
        assertThat(Cpf.de("529.982.247-25").numero()).isEqualTo("52998224725");
    }

    @Test
    @DisplayName("PAC-02: CPF sem máscara é guardado como veio")
    void semMascaraGuardaComoVeio() {
        assertThat(Cpf.de("52998224725").numero()).isEqualTo("52998224725");
    }

    @Test
    @DisplayName("PAC-02/PAC-07: com e sem máscara, é o mesmo CPF")
    void comESemMascaraSaoIguais() {
        assertThat(Cpf.de("168.995.350-09")).isEqualTo(Cpf.de("16899535009"));
    }

    // ------------------------------------------------------------------ PAC-03

    @ParameterizedTest
    @ValueSource(strings = {
            "529.982.247-26",   // exemplo da spec e do PDF: segundo dígito errado
            "52998224735",      // primeiro dígito errado
            "52998224752",      // dígitos verificadores trocados
            "12345678900"       // sequência qualquer
    })
    @DisplayName("PAC-03: CPF com dígito verificador errado é recusado")
    void digitoVerificadorErrado(String valor) {
        deveRecusar(valor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"52998224725", "16899535009", "34281346058", "71359820450", "90512738602"})
    @DisplayName("PAC-03: os CPFs do PDF têm dígitos verificadores válidos")
    void cpfsDoEnunciadoSaoValidos(String valor) {
        assertThat(Cpf.de(valor).numero()).isEqualTo(valor);
    }

    // ------------------------------------------------------------------ PAC-04

    @ParameterizedTest
    @ValueSource(strings = {
            "00000000000", "11111111111", "22222222222", "33333333333", "44444444444",
            "55555555555", "66666666666", "77777777777", "88888888888", "99999999999",
            "111.111.111-11"
    })
    @DisplayName("PAC-04: CPF com todos os dígitos iguais é recusado, mesmo com o cálculo fechando")
    void todosOsDigitosIguais(String valor) {
        deveRecusar(valor);
    }

    // ------------------------------------------------------------------ PAC-05

    @ParameterizedTest
    @ValueSource(strings = {"5299822472", "529982247250", "529.982.247-2", "529.982.247-250", "1"})
    @DisplayName("PAC-05: CPF com menos ou mais de 11 dígitos é recusado")
    void quantidadeErradaDeDigitos(String valor) {
        deveRecusar(valor);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("PAC-05: CPF ausente ou em branco é recusado")
    void ausenteOuEmBranco(String valor) {
        deveRecusar(valor);
    }

    // ------------------------------------------------------------------ PAC-06

    @ParameterizedTest
    @ValueSource(strings = {"52998224725", "529.982.247-25", "  52998224725  ", " 529.982.247-25 ", "\t52998224725\n"})
    @DisplayName("PAC-06: aceita só dígitos ou a máscara padrão, com espaços nas pontas removidos (inclusive tab e quebra de linha)")
    void formatosAceitos(String valor) {
        assertThat(Cpf.de(valor).numero()).isEqualTo("52998224725");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "529a982247-25",    // letra
            "5.2.9-98224725",   // pontuação fora do lugar
            "529982247-25",     // máscara pela metade
            "529.982.24725",    // máscara pela metade
            "529-982-247.25",   // pontuação trocada
            "529 982 247 25",   // espaços no meio
            "529.982.247 -25",  // espaço no meio da máscara
            "529/982/247-25",   // outro separador
            "５２９９８２２４７２５", // dígitos de largura cheia (não ASCII)
            "٥٢٩٩٨٢٢٤٧٢٥"       // dígitos arábico-índicos (não ASCII)
    })
    @DisplayName("PAC-06: qualquer outro formato é recusado")
    void formatosRecusados(String valor) {
        deveRecusar(valor);
    }

    // ------------------------------------------------------------------ invariante e LGPD

    @Test
    @DisplayName("D5: o construtor também valida, então não existe Cpf inválido em memória")
    void construtorValida() {
        assertThatThrownBy(() -> new Cpf("52998224726"))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("CPF inválido");
    }

    @Test
    @DisplayName("LGPD: o toString não expõe o CPF inteiro, para não vazar em log")
    void toStringMascarado() {
        assertThat(Cpf.de("52998224725").toString())
                .doesNotContain("52998224725")
                .isEqualTo("Cpf[***.***.***-25]");
    }
}
