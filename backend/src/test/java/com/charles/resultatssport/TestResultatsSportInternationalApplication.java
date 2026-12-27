package com.charles.resultatssport;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import org.springframework.boot.SpringApplication;

/**
 * Lancement en local sans rien installer : "mvn spring-boot:test-run" demarre l'API avec un vrai PostgreSQL
 * temporaire (tout est efface a l'arret).
 */
public class TestResultatsSportInternationalApplication {

    public static void main(String[] args) throws IOException {
        EmbeddedPostgres postgres = EmbeddedPostgres.start();
        System.setProperty("spring.datasource.url", postgres.getJdbcUrl("postgres", "postgres"));
        System.setProperty("spring.datasource.username", "postgres");
        SpringApplication.run(ResultatsSportInternationalApplication.class, args);
    }
}
