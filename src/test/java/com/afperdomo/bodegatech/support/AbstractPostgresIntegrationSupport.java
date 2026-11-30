package com.afperdomo.bodegatech.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base para tests de integración con PostgreSQL real.
 *
 * <p>El contenedor se declara como bean en {@link TestcontainersConfiguration}
 * y Spring Boot lo comparte entre todas las subclases. Liquibase crea el esquema
 * y Hibernate lo valida; cada test se revierte con {@link Transactional}.
 */
@SpringBootTest(properties = {
        "app.api-key=test-api-key",
        "app.aws.access-key-id=test",
        "app.aws.secret-access-key=test"
})
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional
public abstract class AbstractPostgresIntegrationSupport {
}
