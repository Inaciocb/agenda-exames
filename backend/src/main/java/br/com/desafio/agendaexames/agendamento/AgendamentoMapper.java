package br.com.desafio.agendaexames.agendamento;

import org.mapstruct.Mapper;

/**
 * Entidade → resposta (plano 03, D7). O MapStruct gera também a conversão de Paciente, Sala e TipoExame
 * nos resumos, copiando só os campos que existem neles (id e nome; no tipo de exame, também a duração).
 * Chamado dentro da transação do service: as associações são LAZY e o open-in-view está desligado.
 */
@Mapper
public interface AgendamentoMapper {

    AgendamentoResponse paraResposta(Agendamento agendamento);
}
