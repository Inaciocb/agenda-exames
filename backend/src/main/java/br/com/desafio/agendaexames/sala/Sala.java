package br.com.desafio.agendaexames.sala;

import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Sala da clínica (spec 02). Mapeia a tabela "sala" da V1.
 * Sem setters: nasce pela fábrica {@link #nova}, que aplica as regras de criação (plano 01, D9 e D10).
 */
@Entity
@Table(name = "sala")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sala {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Único sem diferenciar maiúsculas (índice uk_sala_nome) e sem espaços nas pontas (ck_sala_nome_sem_espacos). */
    @Column(name = "nome", nullable = false, length = 150)
    private String nome;

    /** O Lombok gera isAtiva() para boolean. */
    @Column(name = "ativa", nullable = false)
    private boolean ativa;

    private Sala(String nome, boolean ativa) {
        this.nome = nome;
        this.ativa = ativa;
    }

    /**
     * Cria uma sala nova, ainda sem id.
     * - O nome é salvo sem os espaços das pontas (SAL-06).
     * - Sem "ativa" informado, a sala nasce ativa (SAL-02).
     *
     * @throws DadosInvalidosException se o nome ficar vazio depois de tirar os espaços. O @NotBlank do DTO
     *         já pega o caso comum; aqui ficam os espaços Unicode que ele deixa passar.
     */
    public static Sala nova(String nome, Boolean ativa) {
        String semEspacosNasPontas = nome.strip();
        if (semEspacosNasPontas.isEmpty()) {
            throw new DadosInvalidosException("O nome da sala é obrigatório");
        }
        return new Sala(semEspacosNasPontas, ativa == null || ativa);
    }
}
