package br.com.desafio.agendaexames.tipoexame;

/** Resposta do POST /tipos-exame: id, nome e duração, como no JSON do PDF. */
public record TipoExameResponse(Long id, String nome, int duracaoMinutos) {
}
