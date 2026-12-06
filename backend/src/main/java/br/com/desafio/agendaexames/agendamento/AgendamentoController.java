package br.com.desafio.agendaexames.agendamento;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rota de agendamento (spec 03). Só traduz HTTP ↔ DTO (constituição §5).
 * Responde 201 sem Location: o PDF não tem GET /agendamentos/{id} para ele apontar (plano 03, Rota).
 */
@RestController
@RequestMapping("/agendamentos")
public class AgendamentoController {

    private final AgendamentoService service;

    public AgendamentoController(AgendamentoService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgendamentoResponse agendar(@Valid @RequestBody NovoAgendamentoRequest request) {
        return service.agendar(request);
    }
}
