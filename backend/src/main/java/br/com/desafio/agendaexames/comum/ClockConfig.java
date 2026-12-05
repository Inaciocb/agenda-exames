package br.com.desafio.agendaexames.comum;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Fonte única do "agora" da aplicação (constituição §7).
 * Quem precisa da data ou hora atual recebe este Clock por injeção; os testes passam um Clock fixo.
 */
@Configuration
public class ClockConfig {

    /** Fuso da clínica: datas e horas da API são interpretadas neste horário local. */
    public static final ZoneId FUSO_DA_CLINICA = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock clock() {
        return Clock.system(FUSO_DA_CLINICA);
    }
}
