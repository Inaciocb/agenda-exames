package br.com.desafio.agendaexames.agendamento;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Corpo do POST /agendamentos (spec 03). Todos os campos são obrigatórios (AG-10).
 * "inicio" em ISO-8601 sem fuso ("2027-12-10T08:30:00"), no horário da clínica (constituição, convenções).
 * Leitura estrita (lenient = FALSE): sem ela, o Jackson descartaria um "Z" final e gravaria 08:30Z como 08:30 da
 * clínica, 3 horas fora do pedido. Com ela, qualquer fuso vira 400 (AG-10; plano 03, D8).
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
        @JsonFormat(lenient = OptBoolean.FALSE)
        LocalDateTime inicio) {
}
