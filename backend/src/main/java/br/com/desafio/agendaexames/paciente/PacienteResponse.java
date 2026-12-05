package br.com.desafio.agendaexames.paciente;

import java.time.LocalDate;

/** Resposta de POST /pacientes e GET /pacientes/{id}, no formato do JSON do PDF. */
public record PacienteResponse(
        Long id,
        String nome,
        String cpf,
        LocalDate dataNascimento,
        String telefone,
        String email) {
}
