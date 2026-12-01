package com.afperdomo.bodegatech.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Reloj de la aplicación. Inyectarlo permite tests deterministas.
 *
 * <p>Usa la zona por defecto del sistema para que {@code LocalDateTime.now(clock)}
 * coincida con las fechas de auditoría de JPA ({@code createdAt}/{@code updatedAt}),
 * que también se generan en la zona local. Con {@code systemUTC()} los campos
 * {@code lastLoginAt} y {@code deletedAt} quedaban desplazados respecto a
 * {@code createdAt}.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
