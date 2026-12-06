package br.com.desafio.agendaexames.agendamento;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    /**
     * Agendamento da sala que se sobrepõe a [inicio, fim) e ocupa horário (qualquer status, exceto CANCELADO).
     * Com mais de um, devolve o que começa mais cedo (AG-02; plano 03, D4).
     * Sobreposição: existente.inicio < fim e existente.fim > inicio. Encostar não conta (AG-03),
     * como no tsrange '[)' da constraint ex_agendamento_sala.
     */
    @Query("""
            select a from Agendamento a
            where a.sala.id = :salaId
              and a.status <> br.com.desafio.agendaexames.agendamento.StatusAgendamento.CANCELADO
              and a.inicio < :fim and a.fim > :inicio
            order by a.inicio
            limit 1""")
    Optional<Agendamento> primeiroConflitoNaSala(@Param("salaId") Long salaId,
                                                 @Param("inicio") LocalDateTime inicio,
                                                 @Param("fim") LocalDateTime fim);

    /** O mesmo para o paciente, em qualquer sala (AG-05, AG-06; constraint ex_agendamento_paciente). */
    @Query("""
            select a from Agendamento a
            where a.paciente.id = :pacienteId
              and a.status <> br.com.desafio.agendaexames.agendamento.StatusAgendamento.CANCELADO
              and a.inicio < :fim and a.fim > :inicio
            order by a.inicio
            limit 1""")
    Optional<Agendamento> primeiroConflitoDoPaciente(@Param("pacienteId") Long pacienteId,
                                                     @Param("inicio") LocalDateTime inicio,
                                                     @Param("fim") LocalDateTime fim);

    /**
     * Agenda do dia (spec 05; plano 05, D1): agendamentos que começam em [de, ate), de qualquer status,
     * com filtros opcionais (null = sem filtro) por sala e por status. A ordem e a página vêm do Pageable
     * (o service usa inicio, id). O join fetch carrega paciente, sala e tipo de exame na mesma consulta;
     * a countQuery conta sem eles.
     */
    @Query(value = """
            select a from Agendamento a
              join fetch a.paciente
              join fetch a.sala
              join fetch a.tipoExame
            where a.inicio >= :de and a.inicio < :ate
              and (:salaId is null or a.sala.id = :salaId)
              and (:status is null or a.status = :status)""",
            countQuery = """
            select count(a) from Agendamento a
            where a.inicio >= :de and a.inicio < :ate
              and (:salaId is null or a.sala.id = :salaId)
              and (:status is null or a.status = :status)""")
    Page<Agendamento> agendaDoDia(@Param("de") LocalDateTime de,
                                  @Param("ate") LocalDateTime ate,
                                  @Param("salaId") Long salaId,
                                  @Param("status") StatusAgendamento status,
                                  Pageable pageable);
}
