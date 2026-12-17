package com.afperdomo.bodegatech.module.auth;

import com.afperdomo.bodegatech.common.exception.AccountLockedException;
import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.EmailAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.RegistrationDisabledException;
import com.afperdomo.bodegatech.config.JsonRememberMeServices;
import com.afperdomo.bodegatech.config.SessionRevocationService;
import com.afperdomo.bodegatech.module.auth.dto.request.ChangePasswordRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.LoginRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.RegisterRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.UpdateProfileRequest;
import com.afperdomo.bodegatech.module.auth.dto.response.AuthUserDto;
import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.auth.mapper.AuthUserMapper;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.module.auth.service.AuthService;
import com.afperdomo.bodegatech.module.auth.service.LoginThrottleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthUserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private SecurityContextRepository securityContextRepository;
    @Mock
    private SessionAuthenticationStrategy sessionAuthenticationStrategy;
    @Mock
    private JsonRememberMeServices rememberMeServices;
    @Mock
    private LogoutHandler logoutHandler;
    @Mock
    private SessionRevocationService sessionRevocationService;
    @Mock
    private LoginThrottleService loginThrottleService;

    private AuthService authService;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
    private UUID userId;
    private User user;
    private AuthUserDto userDto;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                userMapper,
                passwordEncoder,
                authenticationManager,
                securityContextRepository,
                sessionAuthenticationStrategy,
                rememberMeServices,
                logoutHandler,
                sessionRevocationService,
                loginThrottleService,
                clock);
        ReflectionTestUtils.setField(authService, "registrationEnabled", true);
        userId = UUID.randomUUID();
        user = User.builder()
                .name("Ana Pérez")
                .email("ana@example.com")
                .passwordHash("encoded")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
        user.setId(userId);
        userDto = AuthUserDto.builder()
                .id(userId)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registerCreatesOperatorAndNormalizesData() {
        RegisterRequest request = RegisterRequest.builder()
                .name("  Ana Pérez  ")
                .email("  ANA@Example.COM ")
                .password("Secret123!")
                .build();

        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("encoded");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(userId);
            return saved;
        });
        when(userMapper.toDto(any(User.class))).thenReturn(userDto);

        AuthUserDto result = authService.register(request);

        assertThat(result).isSameAs(userDto);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("ana@example.com");
        assertThat(captor.getValue().getName()).isEqualTo("Ana Pérez");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("encoded");
        assertThat(captor.getValue().getRoles()).containsExactly(UserRole.OPERADOR);
        assertThat(captor.getValue().getIsActive()).isTrue();
        verify(userMapper).toDto(captor.getValue());
    }

    @Test
    void registerFailsWhenRegistrationIsDisabled() {
        ReflectionTestUtils.setField(authService, "registrationEnabled", false);

        assertThatThrownBy(() -> authService.register(RegisterRequest.builder()
                .name("Ana")
                .email("ana@example.com")
                .password("Secret123!")
                .build()))
                .isInstanceOf(RegistrationDisabledException.class);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void registerFailsWhenEmailAlreadyExists() {
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(RegisterRequest.builder()
                .name("Ana")
                .email("ana@example.com")
                .password("Secret123!")
                .build()))
                .isInstanceOf(EmailAlreadyExistsException.class)
                .hasMessageContaining("ana@example.com");

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerTranslatesUniqueConstraintRaceToEmailConflict() {
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("encoded");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(RegisterRequest.builder()
                .name("Ana")
                .email("ana@example.com")
                .password("Secret123!")
                .build()))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void loginCreatesSessionAndRememberMeToken() {
        LoginRequest request = LoginRequest.builder()
                .email(" ANA@Example.COM ")
                .password("Secret123!")
                .rememberMe(true)
                .build();
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();

        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userMapper.toDto(user)).thenReturn(userDto);

        AuthUserDto result = authService.login(request, httpRequest, httpResponse);

        assertThat(result).isSameAs(userDto);
        ArgumentCaptor<Authentication> authCaptor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(authCaptor.capture());
        assertThat(authCaptor.getValue().getPrincipal()).isEqualTo("ana@example.com");
        verify(sessionAuthenticationStrategy).onAuthentication(authentication, httpRequest, httpResponse);
        verify(securityContextRepository).saveContext(any(SecurityContext.class), eq(httpRequest), eq(httpResponse));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(authentication);
        assertThat(httpRequest.getAttribute(JsonRememberMeServices.REMEMBER_ME_ATTRIBUTE)).isEqualTo(true);
        assertThat(user.getLastLoginAt()).isEqualTo(LocalDateTime.ofInstant(clock.instant(), clock.getZone()));
        verify(rememberMeServices).loginSuccess(httpRequest, httpResponse, authentication);
        verify(loginThrottleService).assertAllowed("ana@example.com");
        verify(loginThrottleService).recordSuccess("ana@example.com");
    }

    @Test
    void loginRecordsFailureWhenCredentialsAreInvalid() {
        LoginRequest request = LoginRequest.builder()
                .email("ana@example.com")
                .password("mala")
                .build();
        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(request, httpRequest, httpResponse))
                .isInstanceOf(BadCredentialsException.class);

        verify(loginThrottleService).assertAllowed("ana@example.com");
        verify(loginThrottleService).recordFailure("ana@example.com");
        verify(loginThrottleService, never()).recordSuccess(any());
        verifyNoInteractions(sessionAuthenticationStrategy, rememberMeServices);
    }

    @Test
    void loginStopsWhenTheAccountIsLocked() {
        LoginRequest request = LoginRequest.builder()
                .email("ana@example.com")
                .password("Secret123!")
                .build();
        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();

        doThrow(new AccountLockedException(42))
                .when(loginThrottleService).assertAllowed("ana@example.com");

        assertThatThrownBy(() -> authService.login(request, httpRequest, httpResponse))
                .isInstanceOf(AccountLockedException.class)
                .hasMessageContaining("42 segundos");

        verifyNoInteractions(authenticationManager, rememberMeServices);
        verify(loginThrottleService, never()).recordSuccess(any());
    }

    @Test
    void loginWithoutRememberMeStoresFalseFlag() {
        LoginRequest request = LoginRequest.builder()
                .email("ana@example.com")
                .password("Secret123!")
                .rememberMe(false)
                .build();
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();

        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userMapper.toDto(user)).thenReturn(userDto);

        authService.login(request, httpRequest, httpResponse);

        assertThat(httpRequest.getAttribute(JsonRememberMeServices.REMEMBER_ME_ATTRIBUTE)).isEqualTo(false);
        verify(rememberMeServices).loginSuccess(httpRequest, httpResponse, authentication);
    }

    @Test
    void meReturnsCurrentUser() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userMapper.toDto(user)).thenReturn(userDto);

        assertThat(authService.me(authentication)).isSameAs(userDto);
    }

    @Test
    void meRejectsMissingAuthentication() {
        assertThatThrownBy(() -> authService.me(null))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void meRejectsUnauthenticatedToken() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .unauthenticated("ana@example.com", "Secret123!");

        assertThatThrownBy(() -> authService.me(authentication))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void meRejectsUnknownUser() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("nadie@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("nadie@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.me(authentication))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void updateProfileTrimsNameAndReturnsDto() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDto(user)).thenReturn(userDto);

        AuthUserDto result = authService.updateProfile(
                UpdateProfileRequest.builder().name("  Ana Actualizada  ").build(),
                authentication);

        assertThat(result).isSameAs(userDto);
        assertThat(user.getName()).isEqualTo("Ana Actualizada");
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordVerifiesCurrentAndRevokesOtherSessions() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Actual123!", "encoded")).thenReturn(true);
        when(passwordEncoder.matches("Nueva123!", "encoded")).thenReturn(false);
        when(passwordEncoder.encode("Nueva123!")).thenReturn("new-hash");
        when(userRepository.save(user)).thenReturn(user);

        authService.changePassword(
                ChangePasswordRequest.builder()
                        .currentPassword("Actual123!")
                        .newPassword("Nueva123!")
                        .build(),
                authentication,
                "session-1");

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(sessionRevocationService).revokeOthers("ana@example.com", "session-1");
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Mala123!", "encoded")).thenReturn(false);

        assertThatThrownBy(() -> authService.changePassword(
                ChangePasswordRequest.builder()
                        .currentPassword("Mala123!")
                        .newPassword("Nueva123!")
                        .build(),
                authentication,
                "session-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("contraseña actual no es correcta");

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(sessionRevocationService);
    }

    @Test
    void changePasswordRejectsSamePassword() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Actual123!", "encoded")).thenReturn(true);

        assertThatThrownBy(() -> authService.changePassword(
                ChangePasswordRequest.builder()
                        .currentPassword("Actual123!")
                        .newPassword("Actual123!")
                        .build(),
                authentication,
                "session-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diferente a la actual");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void logoutRevokesRememberMeAndInvalidatesSession() {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        authService.logout(request, response, authentication);

        verify(rememberMeServices).logout(request, response, authentication);
        verify(logoutHandler).logout(request, response, authentication);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
