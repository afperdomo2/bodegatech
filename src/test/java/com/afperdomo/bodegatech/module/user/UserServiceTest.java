package com.afperdomo.bodegatech.module.user;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.EmailAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.module.user.dto.request.CreateUserRequest;
import com.afperdomo.bodegatech.module.user.dto.request.ResetPasswordRequest;
import com.afperdomo.bodegatech.module.user.dto.request.UpdateUserRequest;
import com.afperdomo.bodegatech.module.user.dto.response.UserDetail;
import com.afperdomo.bodegatech.module.user.dto.response.UserDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserStatsDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserSummaryDto;
import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.mapper.UserMapper;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.module.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private SessionRegistry sessionRegistry;
    @Mock
    private PersistentTokenRepository persistentTokenRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);

    private UserService service;
    private UUID userId;
    private User user;
    private UserDto userDto;
    private UserSummaryDto summaryDto;
    private UserDetail detail;

    @BeforeEach
    void setUp() {
        service = new UserService(
                userRepository,
                userMapper,
                passwordEncoder,
                sessionRegistry,
                persistentTokenRepository,
                clock);
        userId = UUID.randomUUID();
        user = User.builder()
                .name("Ana Pérez")
                .email("ana@example.com")
                .passwordHash("hash")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
        user.setId(userId);
        userDto = UserDto.builder()
                .id(userId)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
        summaryDto = UserSummaryDto.builder()
                .id(userId)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
        detail = UserDetail.builder()
                .id(userId)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    @Test
    void findAllReturnsPageFromRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> page = new PageImpl<>(List.of(user), pageable, 1);
        when(userRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(userMapper.toSummaryDto(user)).thenReturn(summaryDto);

        Page<UserSummaryDto> result = service.findAll(pageable, true, UserRole.OPERADOR, "ana", false);

        assertThat(result.getContent()).containsExactly(summaryDto);
    }

    @Test
    void getStatsReturnsAllCounters() {
        when(userRepository.countByDeletedAtIsNull()).thenReturn(5L);
        when(userRepository.countByIsActiveTrueAndDeletedAtIsNull()).thenReturn(3L);
        when(userRepository.countByIsActiveFalseAndDeletedAtIsNull()).thenReturn(2L);
        when(userRepository.countByDeletedAtIsNotNull()).thenReturn(1L);

        UserStatsDto stats = service.getStats();

        assertThat(stats.getTotal()).isEqualTo(5);
        assertThat(stats.getActive()).isEqualTo(3);
        assertThat(stats.getInactive()).isEqualTo(2);
        assertThat(stats.getDeleted()).isEqualTo(1);
    }

    @Test
    void findByIdReturnsDetailOrThrows() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userMapper.toDetail(user)).thenReturn(detail);

        assertThat(service.findById(userId)).isSameAs(detail);

        UUID missing = UUID.randomUUID();
        when(userRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(missing))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createNormalizesEmailAndRoles() {
        CreateUserRequest request = CreateUserRequest.builder()
                .name(" Ana ")
                .email(" ANA@Example.COM ")
                .password("Secret123!")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("encoded");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(userId);
            return saved;
        });
        when(userMapper.toDto(any(User.class))).thenReturn(userDto);

        UserDto result = service.create(request);

        assertThat(result).isSameAs(userDto);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Ana");
        assertThat(captor.getValue().getEmail()).isEqualTo("ana@example.com");
        assertThat(captor.getValue().getRoles()).containsExactly(UserRole.OPERADOR);
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("encoded");
    }

    @Test
    void createRejectsDuplicateEmailAndEmptyRoles() {
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.create(CreateUserRequest.builder()
                .name("Ana")
                .email("ana@example.com")
                .password("Secret123!")
                .roles(Set.of(UserRole.OPERADOR))
                .build()))
                .isInstanceOf(EmailAlreadyExistsException.class);

        assertThatThrownBy(() -> service.create(CreateUserRequest.builder()
                .name("Ana")
                .email("otra@example.com")
                .password("Secret123!")
                .roles(Set.of())
                .build()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("al menos un rol");
    }

    @Test
    void updateSelfCannotChangeRoleOrDeactivate() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.update(userId, UpdateUserRequest.builder()
                .roles(Set.of(UserRole.ADMIN))
                .build(), user.getEmail()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("propio rol");

        assertThatThrownBy(() -> service.update(userId, UpdateUserRequest.builder()
                .isActive(false)
                .build(), user.getEmail()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("desactivar");
    }

    @Test
    void updateBlocksRemovingLastActiveAdmin() {
        user.setRoles(Set.of(UserRole.ADMIN));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.countByRolesContainingAndIsActiveTrueAndDeletedAtIsNull(UserRole.ADMIN))
                .thenReturn(1L);

        assertThatThrownBy(() -> service.update(userId, UpdateUserRequest.builder()
                .roles(Set.of(UserRole.OPERADOR))
                .build(), "admin@example.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("administradores activos");
    }

    @Test
    void updateChangesEmailAndRevokesOldAccess() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("nueva@example.com", userId)).thenReturn(false);
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDto(user)).thenReturn(userDto);
        UserDetails principal = mock(UserDetails.class);
        when(principal.getUsername()).thenReturn("ana@example.com");
        when(sessionRegistry.getAllPrincipals()).thenReturn(List.of(principal));
        SessionInformation session = mock(SessionInformation.class);
        when(sessionRegistry.getAllSessions(principal, false)).thenReturn(List.of(session));

        service.update(userId, UpdateUserRequest.builder()
                .email("NUEVA@Example.COM")
                .build(), "admin@example.com");

        assertThat(user.getEmail()).isEqualTo("nueva@example.com");
        verify(session).expireNow();
        verify(persistentTokenRepository).removeUserTokens("ana@example.com");
    }

    @Test
    void updateRejectsDeletedUserAndDuplicateEmail() {
        user.setDeletedAt(java.time.LocalDateTime.now());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.update(userId, UpdateUserRequest.builder().name("X").build(), "admin@example.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("eliminado");

        user.setDeletedAt(null);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("ocupado@example.com", userId)).thenReturn(true);
        assertThatThrownBy(() -> service.update(userId, UpdateUserRequest.builder().email("ocupado@example.com").build(), "admin@example.com"))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void resetPasswordEncodesAndRevokesSessions() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("Nueva123!")).thenReturn("new-hash");
        when(userRepository.save(user)).thenReturn(user);

        service.resetPassword(userId, ResetPasswordRequest.builder().newPassword("Nueva123!").build());

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(persistentTokenRepository).removeUserTokens("ana@example.com");
    }

    @Test
    void deleteSoftDeletesAndRevokesAccess() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        service.delete(userId, "admin@example.com");

        assertThat(user.getDeletedAt()).isNotNull();
        assertThat(user.getIsActive()).isFalse();
        verify(persistentTokenRepository).removeUserTokens("ana@example.com");
    }

    @Test
    void deleteRejectsSelfAndLastAdmin() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.delete(userId, user.getEmail()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("propia cuenta");

        user.setRoles(Set.of(UserRole.ADMIN));
        when(userRepository.countByRolesContainingAndIsActiveTrueAndDeletedAtIsNull(UserRole.ADMIN))
                .thenReturn(1L);
        assertThatThrownBy(() -> service.delete(userId, "admin@example.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("último administrador");
    }

    @Test
    void deleteRejectsAlreadyDeletedUser() {
        user.setDeletedAt(java.time.LocalDateTime.now());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.delete(userId, "admin@example.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ya está eliminado");
    }
}
