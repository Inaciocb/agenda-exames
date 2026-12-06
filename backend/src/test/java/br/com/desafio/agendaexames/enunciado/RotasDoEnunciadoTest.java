package br.com.desafio.agendaexames.enunciado;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PDF, Endpoints: "Implemente exatamente estas rotas." Lê do Spring as rotas realmente expostas (método + caminho)
 * e confere que são exatamente as sete do PDF, com os métodos decididos nos planos 01 a 05: nem uma a mais,
 * nem uma a menos. O /error do próprio Spring fica de fora.
 * Limite: lê só as rotas de @RequestMapping (o projeto não tem rotas funcionais, Actuator nem springdoc) e compara
 * "método + caminho", sem as outras condições (params, headers, consumes).
 */
@SpringBootTest
class RotasDoEnunciadoTest {

    private static final Set<String> ROTAS_DO_PDF = Set.of(
            "POST /pacientes",
            "GET /pacientes/{id}",
            "POST /salas",
            "POST /tipos-exame",
            "POST /agendamentos",
            "PATCH /agendamentos/{id}/status",
            "GET /agendamentos");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapeamentos;

    @Test
    @DisplayName("PDF, Endpoints: as rotas expostas são exatamente as do enunciado")
    void rotasExpostas() {
        Set<String> expostas = new TreeSet<>();
        mapeamentos.getHandlerMethods().keySet().forEach(info ->
                info.getPatternValues().stream()
                        .filter(caminho -> !caminho.equals("/error"))
                        .forEach(caminho -> {
                            if (info.getMethodsCondition().getMethods().isEmpty()) {
                                // Mapeamento sem método aceita todos: aparece como "*" e faz o teste falhar.
                                expostas.add("* " + caminho);
                            }
                            info.getMethodsCondition().getMethods()
                                    .forEach(metodo -> expostas.add(metodo + " " + caminho));
                        }));

        assertThat(expostas).containsExactlyInAnyOrderElementsOf(ROTAS_DO_PDF);
    }
}
