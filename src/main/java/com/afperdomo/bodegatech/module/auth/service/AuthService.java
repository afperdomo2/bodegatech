package com.afperdomo.bodegatech.module.auth.service;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.EmailAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.RegistrationDisabledException;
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
import com.afperdomo.bodegatech.config.JsonRememberMeServices;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

/**
 * Servicio de autenticación.
 *
 * <p>Registra cuentas, valida credenciales contra BCrypt, crea la sesión HTTP y
 * opcionalmente emite un token persistente de remember-me. No implementa
 * autorización: solo construye la identidad y sus authorities.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final AuthUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final JsonRememberMeServices rememberMeServices;
    private final LogoutHandler logoutHandler;
    private final SessionRevocationService sessionRevocationService;
    private final LoginThrottleService loginThrottleService;
    private final Clock clock;

    @Value("${app.auth.registration-enabled:true}")
    private boolean registrationEnabled;

    /**
     * Crea una cuenta con rol OPERADOR. El rol nunca se acepta desde el cliente.
     */
    public AuthUserDto register(RegisterRequest request) {
        if (!registrationEnabled) {
            throw new RegistrationDisabledException();
        }

        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Carrera entre dos registros simultáneos: el UNIQUE de email decide.
            throw new EmailAlreadyExistsException(email);
        }

        log.info("Cuenta registrada: {}", user.getEmail());
        return userMapper.toDto(user);
    }

    /**
     * Autentica, crea la sesión y, si se pidió, emite el token de remember-me.
     *
     * <p>Antes de comprobar la contraseña verifica el límite de intentos fallidos de la cuenta.
     * Un fallo de credenciales suma uno; un login correcto borra el contador.
     */
    public AuthUserDto login(LoginRequest request, HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        String email = normalizeEmail(request.getEmail());
        loginThrottleService.assertAllowed(email);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.getPassword()));
        } catch (BadCredentialsException ex) {
            loginThrottleService.recordFailure(email);
            throw ex;
        }
        loginThrottleService.recordSuccess(email);

        sessionAuthenticationStrategy.onAuthentication(authentication, httpRequest, httpResponse);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        boolean rememberMe = Boolean.TRUE.equals(request.getRememberMe());
        httpRequest.setAttribute(JsonRememberMeServices.REMEMBER_ME_ATTRIBUTE, rememberMe);
        rememberMeServices.loginSuccess(httpRequest, httpResponse, authentication);

        User user = findUser(email);
        user.setLastLoginAt(LocalDateTime.now(clock));
        userRepository.save(user);

        log.info("Inicio de sesión correcto: {}", email);
        return userMapper.toDto(user);
    }

    /**
     * Devuelve el usuario de la sesión actual.
     */
    @Transactional(readOnly = true)
    public AuthUserDto me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UsernameNotFoundException("Usuario no autenticado");
        }
        return userMapper.toDto(findUser(authentication.getName()));
    }

    /**
     * Actualiza el nombre del usuario autenticado.
     *
     * <p>Email y roles quedan fuera del autoservicio: los gestiona un
     * administrador.
     */
    public AuthUserDto updateProfile(UpdateProfileRequest request, Authentication authentication) {
        User user = findUser(authentication.getName());
        user.setName(request.getName().trim());
        user = userRepository.save(user);
        log.info("Perfil actualizado: {}", user.getEmail());
        return userMapper.toDto(user);
    }

    /**
     * Cambia la contraseña del usuario autenticado.
     *
     * <p>Verifica la contraseña actual antes de guardar la nueva. Conserva la
     * sesión desde la que se hace el cambio y revoca las demás sesiones y los
     * tokens de remember-me.
     */
    public void changePassword(ChangePasswordRequest request, Authentication authentication,
            String currentSessionId) {

        User user = findUser(authentication.getName());
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException(
                    "INVALID_CURRENT_PASSWORD",
                    "La contraseña actual no es correcta");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException(
                    "PASSWORD_UNCHANGED",
                    "La nueva contraseña debe ser diferente a la actual");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        sessionRevocationService.revokeOthers(user.getEmail(), currentSessionId);
        log.info("Contraseña actualizada por el propio usuario: {}", user.getEmail());
    }

    /**
     * Invalida la sesión y revoca el token persistente de remember-me.
     */
    public void logout(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) {
        rememberMeServices.logout(request, response, authentication);
        logoutHandler.logout(request, response, authentication);
        SecurityContextHolder.clearContext();
        log.info("Sesión cerrada");
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
