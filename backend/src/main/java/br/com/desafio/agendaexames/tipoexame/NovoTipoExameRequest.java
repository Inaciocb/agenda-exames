package br.com.desafio.agendaexames.tipoexame;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Corpo do POST /tipos-exame (spec 02).
 * "duracaoMinutos" é Integer, e não int, para que a ausência chegue como null e o @NotNull a recuse (TEX-02).
 * Número com casas decimais (1.5) é recusado pelo Jackson antes daqui (accept-float-as-int: false; plano 01, D6).
 */
public record NovoTipoExameRequest(

        @NotBlank(message = "é obrigatório")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String nome,

        @NotNull(message = "é obrigatória")
        @Positive(message = "deve ser maior que zero")
        Integer duracaoMinutos) {
}
