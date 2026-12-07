package br.com.desafio.agendaexames.schema;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes das migrations contra o PostgreSQL de verdade, no banco agenda_teste (plano 00, D7).
 * O @JdbcTest sobe só o DataSource, o JdbcTemplate e o Flyway (D7.3), e cada teste roda numa transação
 * desfeita no final. replace = NONE: usar o PostgreSQL configurado, e não trocar por um banco em memória.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(BancoDeTesteConfig.class)
class MigrationsTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("MD-01: banco vazio é criado só pelas migrations (V1 e V2 aplicadas com sucesso)")
    void bancoCriadoPelasMigrations() {
        var versoes = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);

        assertThat(versoes).containsExactly("1", "2");
    }

    @Test
    @DisplayName("MD-06: coluna versao existe, é NOT NULL e começa em 0")
    void colunaVersao() {
        String podeSerNula = jdbc.queryForObject("""
                select is_nullable from information_schema.columns
                where table_name = 'agendamento' and column_name = 'versao'""", String.class);

        // Agendamento novo, gravado sem informar a versão: o banco usa o valor padrão.
        Long versao = jdbc.queryForObject("""
                insert into agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status)
                values (1, 3, 3, '2027-12-11 10:00', '2027-12-11 10:20', 'AGENDADO')
                returning versao""", Long.class);

        assertThat(podeSerNula).isEqualTo("NO");
        assertThat(versao).isZero();
    }

    @Test
    @DisplayName("MD-07: índice por início existe (idx_agendamento_inicio)")
    void indicePorInicio() {
        String definicao = jdbc.queryForObject(
                "select indexdef from pg_indexes where indexname = 'idx_agendamento_inicio'", String.class);

        assertThat(definicao).contains("ON public.agendamento").contains("(inicio)");
    }
}
