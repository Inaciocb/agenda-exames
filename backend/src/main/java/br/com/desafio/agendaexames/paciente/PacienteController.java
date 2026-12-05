package br.com.desafio.agendaexames.paciente;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Rotas de paciente (spec 01). Só traduz HTTP ↔ DTO: as regras ficam no service e no domínio (constituição §5).
 * Os erros viram ProblemDetail no TratadorDeErros.
 */
@RestController
@RequestMapping("/pacientes")
public class PacienteController {

    private final PacienteService service;

    public PacienteController(PacienteService service) {
        this.service = service;
    }

    /** 201 com o paciente criado e o cabeçalho Location apontando para GET /pacientes/{id}. */
    @PostMapping
    public ResponseEntity<PacienteResponse> cadastrar(@Valid @RequestBody NovoPacienteRequest request) {
        PacienteResponse criado = service.cadastrar(request);
        // fromCurrentRequestUri, e não fromCurrentRequest: ignora a query string da requisição.
        URI local = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @GetMapping("/{id}")
    public PacienteResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }
}
