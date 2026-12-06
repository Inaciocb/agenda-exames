package br.com.desafio.agendaexames.agendamento;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo do PATCH /agendamentos/{id}/status (spec 04). Exemplo do PDF: {"status": "CONFIRMADO"}.
 * O motivo é opcional aqui: se ele é exigido ou proibido depende do status pedido, e isso é regra de negócio,
 * conferida pela entidade (ST-08, ST-09; plano 04, D2). Aqui só o limite da coluna (D3).
 */
public record MudarStatusRequest(

        @NotNull(message = "é obrigatório. Valores aceitos: AGENDADO, CONFIRMADO, REALIZADO, CANCELADO")
        StatusAgendamento status,

        @Size(max = 500, message = "deve ter no máximo 500 caracteres")
        String motivoCancelamento) {
}
