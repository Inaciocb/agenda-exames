package br.com.desafio.agendaexames.agendamento;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Corpo do POST /agendamentos (spec 03). Todos os campos são obrigatórios (AG-10).
 * "inicio" em ISO-8601 sem fuso ("2027-12-10T08:30:00"), no horário da clínica (constituição, convenções).
 * O "fim" não é aceito: é calculado pela fábrica Agendamento.agendar.
 */
public record NovoAgendamentoRequest(

        @NotNull(message = "é obrigatório")
        Long pacienteId,

        @NotNull(message = "é obrigatório")
        Long salaId,

        @NotNull(message = "é obrigatório")
        Long tipoExameId,

        @NotNull(message = "é obrigatório")
        LocalDateTime inicio) {
}
