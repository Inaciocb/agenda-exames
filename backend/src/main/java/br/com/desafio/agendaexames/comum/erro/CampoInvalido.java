package br.com.desafio.agendaexames.comum.erro;

/** Um item da propriedade "campos" do ProblemDetail de validação (plano 01, D3). */
public record CampoInvalido(String campo, String mensagem) {
}
