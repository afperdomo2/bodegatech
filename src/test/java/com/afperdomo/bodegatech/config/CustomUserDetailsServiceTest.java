package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    @Test
    void loadsActiveAdminWithRoleAuthority() {
        User user = User.builder()
                .name("Admin")
                .email("admin@example.com")
                .passwordHash("{bcrypt}hash")
                .roles(Set.of(UserRole.ADMIN))
                .isActive(true)
                .build();
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));

        UserDetails result = userDetailsService.loadUserByUsername("  ADMIN@Example.COM ");

        assertThat(result.getUsername()).isEqualTo("admin@example.com");
        assertThat(result.getPassword()).isEqualTo("{bcrypt}hash");
        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void marksInactiveUserAsDisabled() {
        User user = User.builder()
                .name("Operador")
                .email("operador@example.com")
                .passwordHash("hash")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(false)
                .build();
        when(userRepository.findByEmailIgnoreCase("operador@example.com")).thenReturn(Optional.of(user));

        UserDetails result = userDetailsService.loadUserByUsername("operador@example.com");

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_OPERADOR");
    }

    @Test
    void throwsWhenUserDoesNotExist() {
        when(userRepository.findByEmailIgnoreCase("nadie@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nadie@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
