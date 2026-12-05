package br.com.desafio.agendaexames.sala;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rota de sala (spec 02). Só traduz HTTP ↔ DTO (constituição §5).
 * Responde 201 sem Location: não há GET /salas/{id} (fora de escopo) para ele apontar (plano 01, Rotas).
 */
@RestController
@RequestMapping("/salas")
public class SalaController {

    private final SalaService service;

    public SalaController(SalaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalaResponse cadastrar(@Valid @RequestBody NovaSalaRequest request) {
        return service.cadastrar(request);
    }
}
