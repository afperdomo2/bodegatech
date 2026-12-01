package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminBootstrap adminBootstrap;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(adminBootstrap, "name", "Administrador");
        ReflectionTestUtils.setField(adminBootstrap, "email", "ADMIN@Example.COM");
        ReflectionTestUtils.setField(adminBootstrap, "password", "Secret123!");
    }

    @Test
    void createsAdminWhenNoAdminExists() {
        when(userRepository.existsByRolesContaining(UserRole.ADMIN)).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("{bcrypt}hash");

        adminBootstrap.run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Administrador");
        assertThat(saved.getEmail()).isEqualTo("admin@example.com");
        assertThat(saved.getPasswordHash()).isEqualTo("{bcrypt}hash");
        assertThat(saved.getRoles()).contains(UserRole.ADMIN);
        assertThat(saved.getIsActive()).isTrue();
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        when(userRepository.existsByRolesContaining(UserRole.ADMIN)).thenReturn(true);

        adminBootstrap.run(null);

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        ReflectionTestUtils.setField(adminBootstrap, "email", "");
        when(userRepository.existsByRolesContaining(UserRole.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> adminBootstrap.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_ADMIN_EMAIL");

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void ignoresConcurrentUniqueConstraintFailure() {
        when(userRepository.existsByRolesContaining(UserRole.ADMIN)).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("{bcrypt}hash");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatCode(() -> adminBootstrap.run(null)).doesNotThrowAnyException();
    }
}
