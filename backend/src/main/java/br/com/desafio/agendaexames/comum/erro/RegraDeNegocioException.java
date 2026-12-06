package br.com.desafio.agendaexames.comum.erro;

/**
 * Categoria "regra de negócio" (constituição): os dados são válidos, mas a operação não é permitida
 * (sala inativa, agendar no passado, transição de status proibida). Vira 422 no TratadorDeErros (plano 01, D2).
 */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
