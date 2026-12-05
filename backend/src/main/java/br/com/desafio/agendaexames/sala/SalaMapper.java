package br.com.desafio.agendaexames.sala;

import org.mapstruct.Mapper;

/** Entidade → resposta (plano 01, D10). A criação passa pela fábrica Sala.nova, não por aqui. */
@Mapper
public interface SalaMapper {

    SalaResponse paraResposta(Sala sala);
}
