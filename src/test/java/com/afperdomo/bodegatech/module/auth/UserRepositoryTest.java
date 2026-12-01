package com.afperdomo.bodegatech.module.auth;

import com.afperdomo.bodegatech.module.auth.entity.User;
import com.afperdomo.bodegatech.module.auth.entity.UserRole;
import com.afperdomo.bodegatech.module.auth.repository.UserRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private UserRepository userRepository;

    @Test
    void findsByEmailIgnoringCaseAndDetectsRole() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User admin = userRepository.saveAndFlush(User.builder()
                .name("Admin")
                .email("admin-" + suffix + "@example.com")
                .passwordHash("{bcrypt}hash")
                .role(UserRole.ADMIN)
                .isActive(true)
                .build());
        User operator = userRepository.saveAndFlush(User.builder()
                .name("Operador")
                .email("operador-" + suffix + "@example.com")
                .passwordHash("{bcrypt}hash")
                .role(UserRole.OPERADOR)
                .isActive(true)
                .build());

        assertThat(userRepository.findByEmailIgnoreCase("ADMIN-" + suffix.toUpperCase() + "@EXAMPLE.COM"))
                .contains(admin);
        assertThat(userRepository.existsByEmailIgnoreCase("OPERADOR-" + suffix.toUpperCase() + "@EXAMPLE.COM"))
                .isTrue();
        assertThat(userRepository.existsByRole(UserRole.ADMIN)).isTrue();
        assertThat(userRepository.findByEmailIgnoreCase("nadie-" + suffix + "@example.com")).isEmpty();
        assertThat(operator.getEmail()).startsWith("operador-");
    }
}
