package com.afperdomo.bodegatech.module.user;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void findsByEmailIgnoringCaseAndDetectsRole() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User admin = userRepository.saveAndFlush(User.builder()
                .name("Admin")
                .email("admin-" + suffix + "@example.com")
                .passwordHash("{bcrypt}hash")
                .roles(Set.of(UserRole.ADMIN))
                .isActive(true)
                .build());
        User operator = userRepository.saveAndFlush(User.builder()
                .name("Operador")
                .email("operador-" + suffix + "@example.com")
                .passwordHash("{bcrypt}hash")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build());

        assertThat(userRepository.findByEmailIgnoreCase("ADMIN-" + suffix.toUpperCase() + "@EXAMPLE.COM"))
                .contains(admin);
        assertThat(userRepository.existsByEmailIgnoreCase("OPERADOR-" + suffix.toUpperCase() + "@EXAMPLE.COM"))
                .isTrue();
        assertThat(userRepository.existsByRolesContaining(UserRole.ADMIN)).isTrue();
        assertThat(userRepository.findByEmailIgnoreCase("nadie-" + suffix + "@example.com")).isEmpty();
        assertThat(operator.getEmail()).startsWith("operador-");
    }

    @Test
    void findAllLoadsRolesInOneBatch() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < 3; i++) {
            userRepository.save(User.builder()
                    .name("Usuario " + i)
                    .email("user" + i + "-" + suffix + "@example.com")
                    .passwordHash("{bcrypt}hash")
                    .roles(Set.of(UserRole.OPERADOR))
                    .isActive(true)
                    .build());
        }

        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        Page<User> page = userRepository.findAll(PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(3);
        assertThat(page.getContent()).allSatisfy(user -> assertThat(user.getRoles()).isNotEmpty());
        assertThat(statistics.getPrepareStatementCount())
                .as("contenido (+ count) y un batch de roles")
                .isLessThanOrEqualTo(2);
    }
}
