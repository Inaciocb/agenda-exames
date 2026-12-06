package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.PaginaResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Rotas de agendamento (specs 03, 04 e 05). Só traduz HTTP ↔ DTO (constituição §5).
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

    /**
     * Agenda do dia (spec 05). As anotações de limite valem pela validação de métodos do próprio Spring MVC
     * (HandlerMethodValidationException → 400 com campos). Sem @Validated na classe: com ele, a validação passaria
     * a outro mecanismo, que lança ConstraintViolationException.
     */
    @GetMapping
    public PaginaResponse<AgendamentoResponse> agendaDoDia(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long salaId,
            @RequestParam(required = false) StatusAgendamento status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "deve ser maior ou igual a 0") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "deve ser maior ou igual a 1")
            @Max(value = 100, message = "deve ser no máximo 100") int size) {
        return service.agendaDoDia(data, salaId, status, page, size);
    }

    /** Muda o status (spec 04). PATCH: altera só uma parte do agendamento (plano 04, D1). */
    @PatchMapping("/{id}/status")
    public AgendamentoResponse mudarStatus(@PathVariable Long id, @Valid @RequestBody MudarStatusRequest request) {
        return service.mudarStatus(id, request);
    }
}
