package br.com.desafio.agendaexames.sala;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo do POST /salas (spec 02).
 * "ativa" pode vir ausente (null): a fábrica Sala.nova aplica o padrão true (SAL-02).
 * O @Size conta os espaços das pontas, porque roda antes do strip (plano 01, D9).
 */
public record NovaSalaRequest(

        @NotBlank(message = "é obrigatório")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String nome,

        Boolean ativa) {
}
