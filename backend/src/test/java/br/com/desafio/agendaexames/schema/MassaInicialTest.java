package br.com.desafio.agendaexames.schema;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spec 06 (SEED-01 a SEED-04): a massa inicial, num banco só dela, o agenda_teste_massa (plano 00, D7.4 e A9).
 * Não sobe o Spring: o Flyway é chamado direto, pela API Java, e cada teste recria o banco do zero.
 * Assim, as sequências estão exatamente como a V2 as deixou, sem depender do que outros testes gastaram (R14).
 */
class MassaInicialTest {

    // A porta e as credenciais são as de desenvolvimento, já públicas no docker-compose.yml (risco R12).
    // logServerErrorDetail=false: o mesmo do application.yml (LGPD, plano 01 D3), porque a massa tem CPF.
    private static final String URL = "jdbc:postgresql://localhost:5433/agenda_teste_massa?logServerErrorDetail=false";

    private final DriverManagerDataSource dataSource = new DriverManagerDataSource(URL, "agenda", "agenda");
    private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

    /**
     * Apaga tudo o que há no banco (clean) e aplica as migrations das pastas dadas (migrate).
     * Só o migrate imita o start da aplicação; o clean é exclusivo dos testes.
     */
    private void recriarBanco(String... pastas) {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(pastas)
                .cleanDisabled(false)
                .load();
        flyway.clean();
        flyway.migrate();
    }

    /**
     * Roda uma consulta que devolve um texto só. As consultas abaixo usam concat_ws, que junta os campos de uma
     * linha com "|", e string_agg, que junta as linhas com ";", em ordem de id: "campo|campo;campo|campo".
     * NULL vira o texto "NULL", para aparecer na comparação. São as mesmas consultas do scripts/testar-banco.sh.
     */
    private String texto(String consulta) {
        return jdbc.queryForObject(consulta, String.class);
    }

    @Test
    @DisplayName("SEED-01: banco vazio recebe os 4 pacientes do PDF, com os mesmos ids e valores")
    void pacientes() {
        recriarBanco("classpath:db/migration", "classpath:db/seed");

        assertThat(texto("""
                select string_agg(concat_ws('|', id, nome, cpf, data_nascimento,
                                            coalesce(telefone, 'NULL'), coalesce(email, 'NULL')), ';' order by id)
                from paciente"""))
                .isEqualTo("1|Ana Paula Rocha|52998224725|1988-03-14|(11) 90000-0001|ana.rocha@exemplo.com;"
                        + "2|Bruno Henrique Lima|16899535009|1975-11-02|(11) 90000-0002|NULL;"
                        + "3|Carla Mendes Souza|34281346058|2001-07-23|NULL|carla.souza@exemplo.com;"
                        + "4|Diego Fernandes Alves|71359820450|1964-01-30|(11) 90000-0004|NULL");
    }

    @Test
    @DisplayName("SEED-01: banco vazio recebe as 4 salas e os 3 tipos de exame do PDF, com os mesmos ids e valores")
    void salasETiposDeExame() {
        recriarBanco("classpath:db/migration", "classpath:db/seed");

        // ativa::text escreve "true"/"false"; sem a conversão, o concat_ws escreveria "t"/"f".
        assertThat(texto("select string_agg(concat_ws('|', id, nome, ativa::text), ';' order by id) from sala"))
                .isEqualTo("1|Sala RX 1|true;2|Sala US 1|true;3|Sala TC 1|true;4|Sala RX 2|false");
        assertThat(texto("select string_agg(concat_ws('|', id, nome, duracao_minutos), ';' order by id) from tipo_exame"))
                .isEqualTo("1|Raio-X de tórax|15;2|Ultrassom de abdome total|30;3|Tomografia de crânio|20");
    }

    @Test
    @DisplayName("SEED-01: banco vazio recebe os 4 agendamentos do PDF, com os mesmos ids e valores")
    void agendamentos() {
        recriarBanco("classpath:db/migration", "classpath:db/seed");

        assertThat(texto("""
                select string_agg(concat_ws('|', id, paciente_id, sala_id, tipo_exame_id, inicio, fim, status,
                                            coalesce(motivo_cancelamento, 'NULL')), ';' order by id)
                from agendamento"""))
                .isEqualTo("1|1|1|1|2027-12-10 08:00:00|2027-12-10 08:15:00|AGENDADO|NULL;"
                        + "2|2|1|1|2027-12-10 08:15:00|2027-12-10 08:30:00|CONFIRMADO|NULL;"
                        + "3|3|2|2|2027-12-10 09:00:00|2027-12-10 09:30:00|AGENDADO|NULL;"
                        + "4|4|1|1|2027-12-10 08:30:00|2027-12-10 08:45:00|CANCELADO|Paciente pediu para remarcar");
    }

    @Test
    @DisplayName("SEED-02: depois da massa, os próximos ids são 5 (paciente), 5 (sala), 4 (tipo de exame) e 5 (agendamento)")
    void proximosIds() {
        recriarBanco("classpath:db/migration", "classpath:db/seed");

        assertThat(proximoId("paciente")).isEqualTo(5);
        assertThat(proximoId("sala")).isEqualTo(5);
        assertThat(proximoId("tipo_exame")).isEqualTo(4);
        assertThat(proximoId("agendamento")).isEqualTo(5);
    }

    /** O id que o banco daria à próxima linha da tabela (nextval da sequência da coluna id). */
    private long proximoId(String tabela) {
        return jdbc.queryForObject("select nextval(pg_get_serial_sequence(?, 'id'))", Long.class, tabela);
    }

    @Test
    @DisplayName("SEED-04: sem a pasta db/seed, as migrations criam as quatro tabelas vazias")
    void semMassaInicial() {
        recriarBanco("classpath:db/migration");

        // Se uma tabela não existisse, o count daria erro, e o teste falharia.
        assertThat(jdbc.queryForObject("select count(*) from paciente", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from sala", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from tipo_exame", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from agendamento", Long.class)).isZero();
    }
}
