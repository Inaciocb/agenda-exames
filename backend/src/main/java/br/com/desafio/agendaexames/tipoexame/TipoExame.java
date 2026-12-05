package br.com.desafio.agendaexames.tipoexame;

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
 * Tipo de exame (spec 02). Mapeia a tabela "tipo_exame" da V1.
 * A duração determina quando o agendamento termina (spec 03).
 * Sem setters: nasce pela fábrica {@link #novo} (plano 01, D10).
 */
@Entity
@Table(name = "tipo_exame")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TipoExame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Não é único: a spec 02 deixa a unicidade fora de escopo. */
    @Column(name = "nome", nullable = false, length = 150)
    private String nome;

    /** Maior que zero (TEX-02): validado no DTO e garantido pelo banco (ck_tipo_exame_duracao). */
    @Column(name = "duracao_minutos", nullable = false)
    private int duracaoMinutos;

    private TipoExame(String nome, int duracaoMinutos) {
        this.nome = nome;
        this.duracaoMinutos = duracaoMinutos;
    }

    /** Cria um tipo de exame novo, ainda sem id. O nome é gravado como veio (plano 01, D9). */
    public static TipoExame novo(String nome, int duracaoMinutos) {
        return new TipoExame(nome, duracaoMinutos);
    }
}
