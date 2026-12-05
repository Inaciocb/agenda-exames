package br.com.desafio.agendaexames.comum.erro;

/** Categoria "dados inválidos" (constituição): vira 400 no TratadorDeErros. */
public class DadosInvalidosException extends RuntimeException {

    public DadosInvalidosException(String mensagem) {
        super(mensagem);
    }
}
