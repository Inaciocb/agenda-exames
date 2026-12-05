package br.com.desafio.agendaexames.tipoexame;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rota de tipo de exame (spec 02). Só traduz HTTP ↔ DTO (constituição §5).
 * Responde 201 sem Location: não há GET /tipos-exame/{id} (fora de escopo) para ele apontar (plano 01, Rotas).
 */
@RestController
@RequestMapping("/tipos-exame")
public class TipoExameController {

    private final TipoExameService service;

    public TipoExameController(TipoExameService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TipoExameResponse cadastrar(@Valid @RequestBody NovoTipoExameRequest request) {
        return service.cadastrar(request);
    }
}
