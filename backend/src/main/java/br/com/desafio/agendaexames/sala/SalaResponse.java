package br.com.desafio.agendaexames.sala;

/** Resposta do POST /salas: id, nome e ativa, como no JSON do PDF. */
public record SalaResponse(Long id, String nome, boolean ativa) {
}
