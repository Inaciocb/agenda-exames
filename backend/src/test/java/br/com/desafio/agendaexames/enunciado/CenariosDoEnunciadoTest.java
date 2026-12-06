package br.com.desafio.agendaexames.enunciado;

import br.com.desafio.agendaexames.comum.ClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Os 12 cenários do JSON do PDF, na ordem em que aparecem, contra a aplicação inteira e o PostgreSQL de verdade
 * (tasks 05, T5). "Cada cenário parte da massa inicial, sem depender dos anteriores" (PDF):
 * - @Transactional desfaz o que cada cenário grava;
 * - o rollback não devolve os números das sequências IDENTITY, e os cenários 1 e 8 esperam o id 5: antes de cada
 *   cenário, as sequências voltam ao maior id gravado (R7 do plano 01);
 * - o "agora" é um Clock fixo em 2027-12-01 12:00, antes das datas do PDF: com o relógio real, os cenários
 *   ficariam vermelhos quando 2027-12-10 passasse (constituição §7).
 * Os códigos HTTP não estão no PDF: são os do plano 01 (D2). As mensagens seguem o PDF (planos 03 e 04, D6).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CenariosDoEnunciadoTest {

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioDoTeste() {
            return Clock.fixed(LocalDateTime.of(2027, 12, 1, 12, 0).atZone(ClockConfig.FUSO_DA_CLINICA).toInstant(),
                    ClockConfig.FUSO_DA_CLINICA);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    /**
     * Antes de cada cenário, para o próximo id ser 5; e depois do rollback, para a suíte não deixar a sequência
     * adiantada no banco de desenvolvimento.
     */
    /**
     * Premissa: o banco está só com a massa inicial (4 pacientes e 4 agendamentos). Um POST manual no banco de
     * desenvolvimento quebraria os cenários 1, 8 e 12 com um erro que parece da API; esta guarda diz o motivo real.
     */
    @BeforeEach
    void bancoSoComAMassa() {
        Long pacientes = jdbc.queryForObject("SELECT max(id) FROM paciente", Long.class);
        Long agendamentos = jdbc.queryForObject("SELECT max(id) FROM agendamento", Long.class);
        if (pacientes != 4L || agendamentos != 4L) {
            throw new IllegalStateException("Banco fora da massa inicial (maior id de paciente " + pacientes
                    + ", de agendamento " + agendamentos + "). Recrie: docker compose down -v && docker compose up -d");
        }
    }

    @BeforeEach
    @AfterTransaction
    void sequenciasNoMaiorId() {
        // Só paciente e agendamento: são as únicas tabelas em que os cenários gravam.
        for (String tabela : new String[] {"paciente", "agendamento"}) {
            jdbc.execute("SELECT setval(pg_get_serial_sequence('" + tabela + "', 'id'), (SELECT max(id) FROM " + tabela + "))");
        }
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions mudarStatus(long id, String corpo) throws Exception {
        return mvc.perform(patch("/agendamentos/" + id + "/status").contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    @DisplayName("Cenário 1 (AG-01, AG-04): agendar no horário de um agendamento cancelado")
    void cenario01() throws Exception {
        enviar("/agendamentos", """
                {"pacienteId": 3, "salaId": 1, "tipoExameId": 1, "inicio": "2027-12-10T08:30:00"}""")
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id": 5,
                         "paciente": {"id": 3, "nome": "Carla Mendes Souza"},
                         "sala": {"id": 1, "nome": "Sala RX 1"},
                         "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                         "inicio": "2027-12-10T08:30:00",
                         "fim": "2027-12-10T08:45:00",
                         "status": "AGENDADO",
                         "motivoCancelamento": null}""", JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("Cenário 2 (AG-02): conflito de horário na mesma sala")
    void cenario02() throws Exception {
        enviar("/agendamentos", """
                {"pacienteId": 4, "salaId": 1, "tipoExameId": 1, "inicio": "2027-12-10T08:10:00"}""")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("A sala 'Sala RX 1' já tem um exame entre 08:00 e 08:15"));
    }

    @Test
    @DisplayName("Cenário 3 (AG-05): paciente com dois exames ao mesmo tempo em salas diferentes")
    void cenario03() throws Exception {
        enviar("/agendamentos", """
                {"pacienteId": 3, "salaId": 3, "tipoExameId": 3, "inicio": "2027-12-10T09:20:00"}""")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("O paciente já tem um exame entre 09:00 e 09:30 em outra sala"));
    }

    @Test
    @DisplayName("Cenário 4 (AG-07): agendar em sala inativa")
    void cenario04() throws Exception {
        enviar("/agendamentos", """
                {"pacienteId": 1, "salaId": 4, "tipoExameId": 1, "inicio": "2027-12-10T10:00:00"}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("A sala 'Sala RX 2' está inativa"));
    }

    @Test
    @DisplayName("Cenário 5 (AG-08): agendar no passado")
    void cenario05() throws Exception {
        enviar("/agendamentos", """
                {"pacienteId": 1, "salaId": 1, "tipoExameId": 1, "inicio": "2025-01-10T08:00:00"}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("Não é permitido agendar no passado"));
    }

    @Test
    @DisplayName("Cenário 6 (PAC-03): cadastrar paciente com CPF inválido")
    void cenario06() throws Exception {
        enviar("/pacientes", """
                {"nome": "Elisa Martins Costa", "cpf": "529.982.247-26", "dataNascimento": "1990-05-05"}""")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.detail").value("CPF inválido"));
    }

    @Test
    @DisplayName("Cenário 7 (PAC-07): cadastrar paciente com CPF já existente (com máscara)")
    void cenario07() throws Exception {
        enviar("/pacientes", """
                {"nome": "Elisa Martins Costa", "cpf": "168.995.350-09", "dataNascimento": "1990-05-05"}""")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Já existe paciente com este CPF"));
    }

    @Test
    @DisplayName("Cenário 8 (PAC-01, PAC-02): cadastrar paciente válido")
    void cenario08() throws Exception {
        enviar("/pacientes", """
                {"nome": "Elisa Martins Costa", "cpf": "905.127.386-02", "dataNascimento": "1990-05-05",
                 "telefone": "(11) 90000-0005"}""")
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id": 5, "nome": "Elisa Martins Costa", "cpf": "90512738602", "dataNascimento": "1990-05-05",
                         "telefone": "(11) 90000-0005", "email": null}""", JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("Cenário 9 (ST-01): confirmar um agendamento")
    void cenario09() throws Exception {
        mudarStatus(1, """
                {"status": "CONFIRMADO"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("CONFIRMADO"));
    }

    @Test
    @DisplayName("Cenário 10 (ST-05): transição de status inválida")
    void cenario10() throws Exception {
        mudarStatus(4, """
                {"status": "CONFIRMADO"}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("CANCELADO é um status final e não pode ser alterado"));
    }

    @Test
    @DisplayName("Cenário 11 (ST-08): cancelar sem motivo")
    void cenario11() throws Exception {
        mudarStatus(3, """
                {"status": "CANCELADO"}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio"))
                .andExpect(jsonPath("$.detail").value("O cancelamento exige um motivo"));
    }

    @Test
    @DisplayName("Cenário 12 (AGD-01, AGD-02): agenda do dia na Sala RX 1")
    void cenario12() throws Exception {
        mvc.perform(get("/agendamentos").param("data", "2027-12-10").param("salaId", "1")
                        .param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"conteudo": [
                           {"id": 1, "paciente": {"id": 1, "nome": "Ana Paula Rocha"},
                            "sala": {"id": 1, "nome": "Sala RX 1"},
                            "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                            "inicio": "2027-12-10T08:00:00", "fim": "2027-12-10T08:15:00",
                            "status": "AGENDADO", "motivoCancelamento": null},
                           {"id": 2, "paciente": {"id": 2, "nome": "Bruno Henrique Lima"},
                            "sala": {"id": 1, "nome": "Sala RX 1"},
                            "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                            "inicio": "2027-12-10T08:15:00", "fim": "2027-12-10T08:30:00",
                            "status": "CONFIRMADO", "motivoCancelamento": null},
                           {"id": 4, "paciente": {"id": 4, "nome": "Diego Fernandes Alves"},
                            "sala": {"id": 1, "nome": "Sala RX 1"},
                            "tipoExame": {"id": 1, "nome": "Raio-X de tórax", "duracaoMinutos": 15},
                            "inicio": "2027-12-10T08:30:00", "fim": "2027-12-10T08:45:00",
                            "status": "CANCELADO", "motivoCancelamento": "Paciente pediu para remarcar"}],
                         "pagina": 0, "tamanho": 20, "totalElementos": 3, "totalPaginas": 1}""",
                        JsonCompareMode.STRICT));
    }
}
