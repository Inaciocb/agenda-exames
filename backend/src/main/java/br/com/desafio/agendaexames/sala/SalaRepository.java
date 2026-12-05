package br.com.desafio.agendaexames.sala;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SalaRepository extends JpaRepository<Sala, Long> {

    /**
     * Existe sala com este nome, sem diferenciar maiúsculas (SAL-05, SAL-06)?
     * Usa lower(), a mesma função do índice uk_sala_nome, para a consulta e o banco decidirem igual (plano 01, D12).
     */
    @Query("select count(s) > 0 from Sala s where lower(s.nome) = lower(:nome)")
    boolean existeComNome(@Param("nome") String nome);
}
