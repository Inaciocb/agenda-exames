package br.com.desafio.agendaexames.tipoexame;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Caso de uso de tipo de exame (spec 02): cadastrar. */
@Service
public class TipoExameService {

    private final TipoExameRepository repository;
    private final TipoExameMapper mapper;

    public TipoExameService(TipoExameRepository repository, TipoExameMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    /** As regras de entrada (TEX-02 a TEX-04) já foram conferidas pelo @Valid do controller. */
    @Transactional
    public TipoExameResponse cadastrar(NovoTipoExameRequest request) {
        TipoExame tipoExame = TipoExame.novo(request.nome(), request.duracaoMinutos());
        return mapper.paraResposta(repository.save(tipoExame));
    }
}
