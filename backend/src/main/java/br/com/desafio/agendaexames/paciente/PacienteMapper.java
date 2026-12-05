package br.com.desafio.agendaexames.paciente;

import org.mapstruct.Mapper;

/**
 * Entidade → resposta (plano 01, D10). O MapStruct gera a implementação (PacienteMapperImpl)
 * em target/generated-sources. A criação do paciente não passa por aqui: passa pela fábrica Paciente.novo.
 */
@Mapper
public interface PacienteMapper {

    PacienteResponse paraResposta(Paciente paciente);
}
