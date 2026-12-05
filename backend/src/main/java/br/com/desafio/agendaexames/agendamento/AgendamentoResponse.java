package br.com.desafio.agendaexames.agendamento;

import java.time.LocalDateTime;

/** Resposta de agendamento, no formato do JSON do PDF (plano 03, D7). */
public record AgendamentoResponse(
        Long id,
        PacienteResumo paciente,
        SalaResumo sala,
        TipoExameResumo tipoExame,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusAgendamento status,
        String motivoCancelamento) {

    public record PacienteResumo(Long id, String nome) {
    }

    public record SalaResumo(Long id, String nome) {
    }

    public record TipoExameResumo(Long id, String nome, int duracaoMinutos) {
    }
}
