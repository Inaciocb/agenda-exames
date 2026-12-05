package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;

import java.util.regex.Pattern;

/**
 * CPF como objeto de domínio (spec 01: PAC-02 a PAC-06; plano 01, D5).
 *
 * Guarda só os 11 dígitos. Todo Cpf que existe em memória é válido: o construtor confere
 * os dígitos verificadores, e {@link #de(String)} aceita apenas os dois formatos da PAC-06.
 *
 * @param numero os 11 dígitos, sem máscara
 */
public record Cpf(String numero) {

    private static final String MENSAGEM = "CPF inválido";

    /** Só dígitos: 52998224725. "\d" casa apenas os dígitos ASCII de 0 a 9. */
    private static final Pattern SO_DIGITOS = Pattern.compile("\\d{11}");

    /** Máscara padrão: 529.982.247-25. */
    private static final Pattern COM_MASCARA = Pattern.compile("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}");

    /**
     * Valida os 11 dígitos: formato, sequência repetida (PAC-04) e dígitos verificadores (PAC-03).
     * Recebe só os 11 dígitos, sem máscara. O valor vindo do cliente deve passar por {@link #de(String)},
     * que trata os formatos aceitos.
     */
    public Cpf {
        if (numero == null || !SO_DIGITOS.matcher(numero).matches()
                || todosIguais(numero) || !digitosVerificadoresConferem(numero)) {
            throw new DadosInvalidosException(MENSAGEM);
        }
    }

    /**
     * Cria o CPF a partir do que o cliente enviou: tira os espaços das pontas, aceita só dígitos ou a
     * máscara padrão (PAC-06) e guarda só os números (PAC-02). Qualquer falha dá "CPF inválido".
     * O strip() remove qualquer espaço em branco das pontas, inclusive tab e quebra de linha, que
     * costumam vir de copiar e colar. Espaço no meio continua sendo recusado.
     */
    public static Cpf de(String valor) {
        if (valor == null) {
            throw new DadosInvalidosException(MENSAGEM);
        }
        String semEspacosNasPontas = valor.strip();
        if (COM_MASCARA.matcher(semEspacosNasPontas).matches()) {
            return new Cpf(semEspacosNasPontas.replace(".", "").replace("-", ""));
        }
        if (SO_DIGITOS.matcher(semEspacosNasPontas).matches()) {
            return new Cpf(semEspacosNasPontas);
        }
        throw new DadosInvalidosException(MENSAGEM);
    }

    /** 111.111.111-11 e parecidos passam no cálculo dos dígitos, mas não são CPFs reais (PAC-04). */
    private static boolean todosIguais(String digitos) {
        return digitos.chars().distinct().count() == 1;
    }

    /**
     * Cálculo oficial: cada dígito verificador é o resto da soma ponderada dividida por 11.
     * Resto menor que 2 dá 0; senão, o dígito é 11 menos o resto.
     * O 1º dígito usa os 9 primeiros (pesos 10 a 2); o 2º usa os 10 primeiros (pesos 11 a 2).
     */
    private static boolean digitosVerificadoresConferem(String digitos) {
        return digitoVerificador(digitos, 9) == digitos.charAt(9) - '0'
                && digitoVerificador(digitos, 10) == digitos.charAt(10) - '0';
    }

    private static int digitoVerificador(String digitos, int quantidade) {
        int soma = 0;
        int peso = quantidade + 1;
        for (int i = 0; i < quantidade; i++) {
            soma += (digitos.charAt(i) - '0') * peso--;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    /** Mostra só os 2 últimos dígitos, para o CPF não aparecer inteiro em log (LGPD). */
    @Override
    public String toString() {
        return "Cpf[***.***.***-" + numero.substring(9) + "]";
    }
}
