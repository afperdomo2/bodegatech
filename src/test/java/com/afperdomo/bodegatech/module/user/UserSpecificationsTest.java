package com.afperdomo.bodegatech.module.user;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.module.user.repository.UserSpecifications;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserSpecificationsTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private UserRepository userRepository;

    @Test
    void filtersByRoleStatusSearchAndDeleted() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User admin = save("Ana Admin", "ana-admin-" + suffix + "@example.com", UserRole.ADMIN, true, null);
        User inactive = save("Beto Operador", "beto-" + suffix + "@example.com", UserRole.OPERADOR, false, null);
        User deleted = save("Carla Eliminada", "carla-" + suffix + "@example.com", UserRole.OPERADOR, false, LocalDateTime.now());

        assertThat(userRepository.findAll(UserSpecifications.notDeleted()))
                .containsExactlyInAnyOrder(admin, inactive);
        assertThat(userRepository.findAll(UserSpecifications.deleted()))
                .containsExactly(deleted);
        assertThat(userRepository.findAll(UserSpecifications.hasRole(UserRole.ADMIN)))
                .containsExactly(admin);
        assertThat(userRepository.findAll(UserSpecifications.hasActiveStatus(false)))
                .containsExactlyInAnyOrder(inactive, deleted);
        assertThat(userRepository.findAll(UserSpecifications.matchesSearch("ana")))
                .containsExactly(admin);
    }

    private User save(String name, String email, UserRole role, boolean active, LocalDateTime deletedAt) {
        return userRepository.saveAndFlush(User.builder()
                .name(name)
                .email(email)
                .passwordHash("{bcrypt}hash")
                .roles(Set.of(role))
                .isActive(active)
                .deletedAt(deletedAt)
                .build());
    }
}
