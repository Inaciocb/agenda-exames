package br.com.desafio.agendaexames.comum.erro;

import org.hibernate.exception.ConstraintViolationException;

import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Descobre o nome da constraint do banco que recusou uma gravação (plano 01, D4; plano 03, R1).
 * 1. O Hibernate guarda o nome na ConstraintViolationException (unique, check, chave estrangeira).
 * 2. Para a violação de exclusão (23P01, constraints EXCLUDE da V1), o Hibernate 6.6 não extrai o nome:
 *    ele é lido da mensagem do PostgreSQL ("violates exclusion constraint \"...\""). Só o nome sai daqui,
 *    nunca o resto da mensagem, que traz os valores gravados.
 */
public final class NomeDaConstraint {

    /** SQLState do PostgreSQL para violação de exclusão: só essa mensagem é lida, nunca a de outro erro. */
    private static final String VIOLACAO_DE_EXCLUSAO = "23P01";

    private static final Pattern EXCLUSAO = Pattern.compile("violates exclusion constraint \"([^\"]+)\"");

    private NomeDaConstraint() {
    }

    /** Nome em minúsculas, ou null se nenhuma causa o informar. */
    public static String de(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacao && violacao.getConstraintName() != null) {
                return violacao.getConstraintName().toLowerCase(Locale.ROOT);
            }
        }
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && VIOLACAO_DE_EXCLUSAO.equals(sql.getSQLState())
                    && sql.getMessage() != null) {
                Matcher nome = EXCLUSAO.matcher(sql.getMessage());
                if (nome.find()) {
                    return nome.group(1).toLowerCase(Locale.ROOT);
                }
            }
        }
        return null;
    }
}
