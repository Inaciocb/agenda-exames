package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** Casos de uso de paciente (spec 01): cadastrar e buscar. */
@Service
public class PacienteService {

    private final PacienteRepository repository;
    private final PacienteMapper mapper;
    private final Clock clock;

    public PacienteService(PacienteRepository repository, PacienteMapper mapper, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * Cadastra o paciente. Ordem das checagens: CPF válido (PAC-03 a PAC-06), nascimento (PAC-09)
     * e, por último, a unicidade (PAC-07), que é a única que consulta o banco.
     * Se duas requisições com o mesmo CPF passarem juntas pela consulta, o banco recusa a segunda
     * (uk_paciente_cpf) e o TratadorDeErros responde 409 com a mesma mensagem (plano 01, D4).
     */
    @Transactional
    public PacienteResponse cadastrar(NovoPacienteRequest request) {
        Cpf cpf = Cpf.de(request.cpf());
        Paciente paciente = Paciente.novo(request.nome(), cpf, request.dataNascimento(),
                request.telefone(), request.email(), LocalDate.now(clock));

        if (repository.existsByCpf(cpf.numero())) {
            throw new ConflitoException("Já existe paciente com este CPF");
        }
        return mapper.paraResposta(repository.save(paciente));
    }

    @Transactional(readOnly = true)
    public PacienteResponse buscar(Long id) {
        return repository.findById(id)
                .map(mapper::paraResposta)
                .orElseThrow(() -> new NaoEncontradoException("Paciente " + id + " não encontrado"));
    }
}
