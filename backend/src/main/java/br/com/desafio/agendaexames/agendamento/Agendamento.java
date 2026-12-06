package br.com.desafio.agendaexames.agendamento;

import br.com.desafio.agendaexames.comum.erro.RegraDeNegocioException;
import br.com.desafio.agendaexames.paciente.Paciente;
import br.com.desafio.agendaexames.sala.Sala;
import br.com.desafio.agendaexames.tipoexame.TipoExame;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Agendamento de um exame (spec 03). Mapeia a tabela "agendamento" da V1.
 * Sem setters: nasce pela fábrica {@link #agendar}, que aplica as regras puras da criação (plano 03, D1 a D3).
 * A coluna "versao" é a trava otimista das mudanças simultâneas (MD-06; plano 04, D4).
 */
@Entity
@Table(name = "agendamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sala_id", nullable = false)
    private Sala sala;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tipo_exame_id", nullable = false)
    private TipoExame tipoExame;

    @Column(name = "inicio", nullable = false)
    private LocalDateTime inicio;

    /** Calculado na criação (início + duração) e gravado: o banco precisa do intervalo pronto (plano 00, D5). */
    @Column(name = "fim", nullable = false)
    private LocalDateTime fim;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StatusAgendamento status;

    /** Só preenchido quando o status é CANCELADO (spec 04). */
    @Column(name = "motivo_cancelamento", length = 500)
    private String motivoCancelamento;

    /**
     * Trava otimista (MD-06): o Hibernate grava com "WHERE id = ? AND versao = ?" e soma 1. Se outra transação
     * gravou antes, nenhuma linha é alterada e a gravação é recusada. Nunca é alterada pelo código.
     */
    @Version
    @Column(name = "versao", nullable = false)
    private Long versao;

    private Agendamento(Paciente paciente, Sala sala, TipoExame tipoExame, LocalDateTime inicio) {
        this.paciente = paciente;
        this.sala = sala;
        this.tipoExame = tipoExame;
        this.inicio = inicio;
        this.fim = inicio.plusMinutes(tipoExame.getDuracaoMinutos());
        this.status = StatusAgendamento.AGENDADO;
    }

    /**
     * Cria um agendamento novo, ainda sem id. Confere, nesta ordem (AG-11):
     * 1. o início precisa ser depois de agora; igual a agora é recusado (AG-08; plano 03, D2);
     * 2. a sala precisa estar ativa (AG-07).
     * Conflitos de horário dependem do banco e ficam no service (plano 03, D4).
     *
     * @param agora o momento atual, vindo do Clock da clínica (constituição §7)
     */
    public static Agendamento agendar(Paciente paciente, Sala sala, TipoExame tipoExame,
                                      LocalDateTime inicio, LocalDateTime agora) {
        if (!inicio.isAfter(agora)) {
            throw new RegraDeNegocioException("Não é permitido agendar no passado");
        }
        if (!sala.isAtiva()) {
            throw new RegraDeNegocioException("A sala '" + sala.getNome() + "' está inativa");
        }
        return new Agendamento(paciente, sala, tipoExame, inicio);
    }

    /**
     * Muda o status (spec 04). Confere, nesta ordem (ST-14; plano 04, D2):
     * 1. status atual final (ST-05, ST-06);
     * 2. transição fora da tabela, inclusive para o mesmo status (ST-07, ST-10);
     * 3. cancelamento sem motivo útil (ST-08);
     * 4. motivo preenchido fora do cancelamento (ST-09).
     * Motivo vazio ou só com espaços conta como ausente; o motivo é guardado sem os espaços das pontas (D3).
     */
    public void mudarStatus(StatusAgendamento novo, String motivo) {
        if (status.isFinal()) {
            throw new RegraDeNegocioException(status + " é um status final e não pode ser alterado");
        }
        if (!status.permitidos().contains(novo)) {
            String permitidas = status.permitidos().stream().map(Enum::name).collect(Collectors.joining(", "));
            throw new RegraDeNegocioException(
                    "Transição de " + status + " para " + novo + " não permitida. Permitidas: " + permitidas);
        }
        boolean temMotivo = motivo != null && !motivo.isBlank();
        if (novo == StatusAgendamento.CANCELADO && !temMotivo) {
            throw new RegraDeNegocioException("O cancelamento exige um motivo");
        }
        if (novo != StatusAgendamento.CANCELADO && temMotivo) {
            throw new RegraDeNegocioException("O motivo só pode ser informado no cancelamento");
        }
        this.status = novo;
        this.motivoCancelamento = temMotivo ? motivo.strip() : null;
    }
}
