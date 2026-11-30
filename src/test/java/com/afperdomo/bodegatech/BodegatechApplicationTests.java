package com.afperdomo.bodegatech;

import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;

/**
 * Smoke test: verifica que el contexto de Spring arranca con Liquibase,
 * Hibernate y el PostgreSQL de Testcontainers.
 */
class BodegatechApplicationTests extends AbstractPostgresIntegrationSupport {

    @Test
    void contextLoads() {
    }
}
