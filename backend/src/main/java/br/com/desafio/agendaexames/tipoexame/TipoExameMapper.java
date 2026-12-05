package br.com.desafio.agendaexames.tipoexame;

import org.mapstruct.Mapper;

/** Entidade → resposta (plano 01, D10). A criação passa pela fábrica TipoExame.novo, não por aqui. */
@Mapper
public interface TipoExameMapper {

    TipoExameResponse paraResposta(TipoExame tipoExame);
}
