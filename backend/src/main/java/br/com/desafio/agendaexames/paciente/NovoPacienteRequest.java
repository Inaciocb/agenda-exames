package br.com.desafio.agendaexames.paciente;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Corpo do POST /pacientes (spec 01).
 * O CPF chega como texto livre e é validado no domínio, pelo {@link Cpf} (plano 01, D5).
 * Os tamanhos máximos são os das colunas da V1 (plano 01, D7; PAC-13).
 */
public record NovoPacienteRequest(

        @NotBlank(message = "é obrigatório")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String nome,

        @NotBlank(message = "é obrigatório")
        String cpf,

        @NotNull(message = "é obrigatória")
        LocalDate dataNascimento,

        @Size(max = 20, message = "deve ter no máximo 20 caracteres")
        String telefone,

        @Email(message = "deve ser um e-mail válido")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String email) {

    /**
     * Opcionais em branco viram null (PAC-10; plano 01, D8).
     * Roda quando o Jackson monta o objeto, antes do @Valid. Por isso o @Email já recebe null:
     * ele recusaria "  " (sem @), e o cadastro precisa ser aceito.
     */
    public NovoPacienteRequest {
        telefone = emBrancoViraNulo(telefone);
        email = emBrancoViraNulo(email);
    }

    private static String emBrancoViraNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor;
    }
}
