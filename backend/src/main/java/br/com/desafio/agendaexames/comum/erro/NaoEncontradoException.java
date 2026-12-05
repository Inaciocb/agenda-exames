package br.com.desafio.agendaexames.comum.erro;

/** Categoria "não encontrado" (constituição): vira 404 no TratadorDeErros. */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
