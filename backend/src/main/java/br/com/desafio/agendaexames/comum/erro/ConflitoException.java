package br.com.desafio.agendaexames.comum.erro;

/** Categoria "conflito" (constituição): vira 409 no TratadorDeErros. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
