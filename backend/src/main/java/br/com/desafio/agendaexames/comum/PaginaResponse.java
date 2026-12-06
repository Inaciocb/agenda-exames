package br.com.desafio.agendaexames.comum;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Página de resultados no formato do PDF (spec 05; plano 05, D5):
 * {"conteudo": [...], "pagina": 0, "tamanho": 20, "totalElementos": 3, "totalPaginas": 1}.
 * O Page do Spring Data não é exposto: é em inglês e o formato dele muda entre versões.
 */
public record PaginaResponse<T>(List<T> conteudo, int pagina, int tamanho, long totalElementos, int totalPaginas) {

    /** Converte uma página de entidades, aplicando o mapeamento a cada item. */
    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> paraResposta) {
        return new PaginaResponse<>(pagina.getContent().stream().map(paraResposta).toList(),
                pagina.getNumber(), pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }
}
