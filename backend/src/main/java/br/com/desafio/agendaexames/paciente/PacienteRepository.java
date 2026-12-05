package br.com.desafio.agendaexames.paciente;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    /** Consulta derivada pelo Spring Data: "select ... where cpf = ?" (PAC-07). */
    boolean existsByCpf(String cpf);
}
