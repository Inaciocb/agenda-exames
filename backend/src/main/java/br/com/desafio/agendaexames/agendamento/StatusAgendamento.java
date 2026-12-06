package br.com.desafio.agendaexames.agendamento;

import java.util.List;

/**
 * Status do agendamento (PDF, seção 4). Gravado como texto (ck_agendamento_status da V1).
 * A tabela de transições da spec 04 mora aqui, num lugar só (plano 04, D2).
 */
public enum StatusAgendamento {
    AGENDADO,
    CONFIRMADO,
    REALIZADO,
    CANCELADO;

    /** Destinos permitidos a partir deste status, na ordem usada na mensagem do ST-07. Vazio = status final. */
    public List<StatusAgendamento> permitidos() {
        return switch (this) {
            case AGENDADO -> List.of(CONFIRMADO, CANCELADO);
            case CONFIRMADO -> List.of(REALIZADO, CANCELADO);
            case REALIZADO, CANCELADO -> List.of();
        };
    }

    public boolean isFinal() {
        return permitidos().isEmpty();
    }
}
