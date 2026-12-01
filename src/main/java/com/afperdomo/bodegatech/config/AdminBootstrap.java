package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * Crea el primer usuario ADMIN a partir de variables de entorno.
 *
 * <p>Es idempotente: si ya existe un ADMIN no hace nada. La contraseña nunca se
 * escribe en logs ni en migraciones; se lee de {@code APP_ADMIN_PASSWORD} y se
 * guarda con el encoder configurado.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.admin.bootstrap.enabled", havingValue = "true")
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.name:Administrador}")
    private String name;

    @Value("${app.admin.email:}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRolesContaining(UserRole.ADMIN)) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "APP_ADMIN_EMAIL y APP_ADMIN_PASSWORD son obligatorios para crear el admin inicial");
        }

        User admin = User.builder()
                .name(name.trim())
                .email(email.trim().toLowerCase(Locale.ROOT))
                .passwordHash(passwordEncoder.encode(password))
                .roles(Set.of(UserRole.ADMIN))
                .isActive(true)
                .build();

        try {
            userRepository.saveAndFlush(admin);
            log.info("Admin inicial creado: {}", admin.getEmail());
        } catch (DataIntegrityViolationException ex) {
            log.warn("El admin inicial ya existe o el email está en uso: {}", admin.getEmail());
        }
    }
}
