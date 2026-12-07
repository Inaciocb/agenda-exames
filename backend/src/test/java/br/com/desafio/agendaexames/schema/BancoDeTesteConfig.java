package br.com.desafio.agendaexames.schema;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Plano 00, D7.2: troca o "migrate" que o Spring Boot faz no start por "clean" + "migrate".
 * Assim, a cada execução dos testes, o agenda_teste é apagado e recriado só pelas migrations V1 e V2,
 * sem depender do que sobrou de execuções anteriores.
 */
@TestConfiguration
class BancoDeTesteConfig {

    @Bean
    FlywayMigrationStrategy apagarERecriar() {
        return flyway -> {
            flyway.clean();
            flyway.migrate();
        };
    }
}
