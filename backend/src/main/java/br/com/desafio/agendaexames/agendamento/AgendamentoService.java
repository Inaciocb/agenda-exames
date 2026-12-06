package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.PaginaResponse;
import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.paciente.PacienteRepository;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.sala.SalaRepository;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import br.com.desafio.agendaexames.tipoexame.TipoExameRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Casos de uso de agendamento: agendar (spec 03), mudar o status (spec 04) e a agenda do dia (spec 05). */
@Service
public class AgendamentoService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    /** Ordem da agenda: pelo início e, no empate, pelo id, para a paginação não repetir nem pular itens (AGD-06). */
    private static final Sort ORDEM_DA_AGENDA = Sort.by("inicio", "id");

    private final AgendamentoRepository agendamentos;
    private final PacienteRepository pacientes;
    private final SalaRepository salas;
    private final TipoExameRepository tiposExame;
    private final AgendamentoMapper mapper;
    private final Clock clock;

    public AgendamentoService(AgendamentoRepository agendamentos, PacienteRepository pacientes,
                              SalaRepository salas, TipoExameRepository tiposExame,
                              AgendamentoMapper mapper, Clock clock) {
        this.agendamentos = agendamentos;
        this.pacientes = pacientes;
        this.salas = salas;
        this.tiposExame = tiposExame;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * Agenda um exame, conferindo as regras na ordem do AG-11 (plano 03, D1). Os dados inválidos já
     * foram recusados pelo @Valid do controller.
     * 1. paciente, sala e tipo de exame existem (404, AG-09);
     * 2. início depois de agora e sala ativa (422, na fábrica: AG-08 e AG-07);
     * 3. sala livre e paciente livre no intervalo (409, AG-02 e AG-05).
     * Por fim grava com saveAndFlush: se outra requisição gravou um conflito entre a consulta e a
     * gravação, o banco recusa aqui, dentro da transação, e o TratadorDeErros responde 409 (D5).
     */
    @Transactional
    public AgendamentoResponse agendar(NovoAgendamentoRequest request) {
        Paciente paciente = pacientes.findById(request.pacienteId())
                .orElseThrow(() -> new NaoEncontradoException("Paciente " + request.pacienteId() + " não encontrado"));
        Sala sala = salas.findById(request.salaId())
                .orElseThrow(() -> new NaoEncontradoException("Sala " + request.salaId() + " não encontrada"));
        TipoExame tipoExame = tiposExame.findById(request.tipoExameId())
                .orElseThrow(() -> new NaoEncontradoException("Tipo de exame " + request.tipoExameId() + " não encontrado"));

        Agendamento novo = Agendamento.agendar(paciente, sala, tipoExame, request.inicio(), LocalDateTime.now(clock));

        agendamentos.primeiroConflitoNaSala(sala.getId(), novo.getInicio(), novo.getFim())
                .ifPresent(existente -> {
                    throw new ConflitoException("A sala '" + sala.getNome() + "' já tem um exame entre "
                            + intervalo(existente));
                });
        agendamentos.primeiroConflitoDoPaciente(paciente.getId(), novo.getInicio(), novo.getFim())
                .ifPresent(existente -> {
                    throw new ConflitoException("O paciente já tem um exame entre " + intervalo(existente)
                            + " em outra sala");
                });

        return mapper.paraResposta(agendamentos.saveAndFlush(novo));
    }

    /**
     * Muda o status (spec 04), na ordem do ST-14. Os dados inválidos já foram recusados pelo @Valid do controller.
     * 1. o agendamento existe (404, ST-11);
     * 2. as regras da máquina de estados, na entidade (422, ST-05 a ST-10; plano 04, D2).
     * Grava com saveAndFlush: se outra requisição mudou o mesmo agendamento, o @Version recusa aqui (MD-06).
     * A exceção não é capturada: o TratadorDeErros responde 409 (plano 04, D4 e R4).
     */
    @Transactional
    public AgendamentoResponse mudarStatus(Long id, MudarStatusRequest request) {
        Agendamento agendamento = agendamentos.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Agendamento " + id + " não encontrado"));

        agendamento.mudarStatus(request.status(), request.motivoCancelamento());

        return mapper.paraResposta(agendamentos.saveAndFlush(agendamento));
    }

    /**
     * Agenda do dia (spec 05; plano 05, D2 a D5). page e size já foram validados pelo controller (AGD-08).
     * O dia vai de 00:00 (inclusive) a 00:00 do dia seguinte (exclusive) (AGD-09). Filtro nulo = sem filtro.
     * O deslocamento (page × size) precisa caber num int, o limite do Hibernate: além disso, dados inválidos,
     * em vez de 500 (D4).
     */
    @Transactional(readOnly = true)
    public PaginaResponse<AgendamentoResponse> agendaDoDia(LocalDate data, Long salaId, StatusAgendamento status,
                                                           int page, int size) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new DadosInvalidosException("A página pedida está além do limite.");
        }
        Page<Agendamento> pagina = agendamentos.agendaDoDia(data.atStartOfDay(), data.plusDays(1).atStartOfDay(),
                salaId, status, PageRequest.of(page, size, ORDEM_DA_AGENDA));
        return PaginaResponse.de(pagina, mapper::paraResposta);
    }

    /** "08:00 e 08:15", como nas mensagens do PDF (plano 03, D6). */
    private static String intervalo(Agendamento agendamento) {
        return agendamento.getInicio().format(HORA) + " e " + agendamento.getFim().format(HORA);
    }
}
