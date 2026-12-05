package br.com.desafio.agendaexames.sala;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Caso de uso de sala (spec 02): cadastrar. */
@Service
public class SalaService {

    private final SalaRepository repository;
    private final SalaMapper mapper;

    public SalaService(SalaRepository repository, SalaMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    /**
     * Primeiro cria a sala em memória, o que tira os espaços das pontas num lugar só (D9). Depois consulta
     * a unicidade com o nome já limpo e só então grava. Se duas requisições passarem juntas pela consulta,
     * o banco recusa a segunda (uk_sala_nome) e o TratadorDeErros responde 409 (D4).
     */
    @Transactional
    public SalaResponse cadastrar(NovaSalaRequest request) {
        Sala sala = Sala.nova(request.nome(), request.ativa());
        if (repository.existeComNome(sala.getNome())) {
            throw new ConflitoException("Já existe sala com este nome");
        }
        return mapper.paraResposta(repository.save(sala));
    }
}
