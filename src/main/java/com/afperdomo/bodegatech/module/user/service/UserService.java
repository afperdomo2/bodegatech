package com.afperdomo.bodegatech.module.user.service;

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
import com.afperdomo.bodegatech.module.user.repository.UserSpecifications;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Administración de usuarios.
 *
 * <p>Incluye borrado lógico, reglas de autoprotección del administrador y
 * revocación inmediata de sesiones y tokens de remember-me cuando cambia el
 * acceso de una cuenta.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionRegistry sessionRegistry;
    private final PersistentTokenRepository persistentTokenRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<UserSummaryDto> findAll(Pageable pageable, Boolean isActive, UserRole role,
            String search, boolean deletedOnly) {
        Specification<User> spec = deletedOnly
                ? UserSpecifications.deleted()
                : UserSpecifications.notDeleted();
        spec = spec
                .and(UserSpecifications.hasActiveStatus(isActive))
                .and(UserSpecifications.hasRole(role))
                .and(UserSpecifications.matchesSearch(search));

        return userRepository.findAll(spec, pageable).map(userMapper::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public UserStatsDto getStats() {
        return UserStatsDto.builder()
                .total(userRepository.countByDeletedAtIsNull())
                .active(userRepository.countByIsActiveTrueAndDeletedAtIsNull())
                .inactive(userRepository.countByIsActiveFalseAndDeletedAtIsNull())
                .deleted(userRepository.countByDeletedAtIsNotNull())
                .build();
    }

    @Transactional(readOnly = true)
    public UserDetail findById(UUID id) {
        return userMapper.toDetail(findUser(id));
    }

    public UserDto create(CreateUserRequest request) {
        Set<UserRole> roles = normalizeRoles(request.getRoles());
        String email = normalizeEmail(request.getEmail());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .roles(roles)
                .isActive(request.getIsActive() == null || request.getIsActive())
                .build();

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyExistsException(email);
        }

        log.info("Usuario creado: {}", user.getEmail());
        return userMapper.toDto(user);
    }

    public UserDto update(UUID id, UpdateUserRequest request, String currentEmail) {
        User user = findUser(id);
        if (user.getDeletedAt() != null) {
            throw new BusinessException("USER_DELETED", "No se puede editar un usuario eliminado");
        }

        String oldEmail = user.getEmail();
        boolean isSelf = oldEmail.equalsIgnoreCase(currentEmail);
        Set<UserRole> newRoles = request.getRoles() == null ? user.getRoles() : normalizeRoles(request.getRoles());
        Boolean newIsActive = request.getIsActive() == null ? user.getIsActive() : request.getIsActive();

        if (isSelf && request.getRoles() != null && !newRoles.equals(user.getRoles())) {
            throw new BusinessException("SELF_ROLE_CHANGE", "No puedes cambiar tu propio rol");
        }
        if (isSelf && Boolean.FALSE.equals(newIsActive)) {
            throw new BusinessException("SELF_DEACTIVATE", "No puedes desactivar tu propia cuenta");
        }

        if (request.getEmail() != null) {
            String newEmail = normalizeEmail(request.getEmail());
            if (!newEmail.equals(oldEmail) && userRepository.existsByEmailIgnoreCaseAndIdNot(newEmail, id)) {
                throw new EmailAlreadyExistsException(newEmail);
            }
        }

        boolean wasActiveAdmin = isActiveAdmin(user);
        boolean willBeActiveAdmin = newIsActive && newRoles.contains(UserRole.ADMIN);
        if (wasActiveAdmin && !willBeActiveAdmin && countActiveAdmins() <= 1) {
            throw new BusinessException(
                    "LAST_ADMIN",
                    "No puedes dejar el sistema sin administradores activos");
        }

        boolean emailChanged = request.getEmail() != null && !normalizeEmail(request.getEmail()).equals(oldEmail);
        boolean rolesChanged = !newRoles.equals(user.getRoles());
        boolean deactivated = Boolean.FALSE.equals(newIsActive) && Boolean.TRUE.equals(user.getIsActive());

        if (request.getName() != null) {
            user.setName(request.getName().trim());
        }
        if (request.getEmail() != null) {
            user.setEmail(normalizeEmail(request.getEmail()));
        }
        if (request.getRoles() != null) {
            user.setRoles(newRoles);
        }
        if (request.getIsActive() != null) {
            user.setIsActive(newIsActive);
        }

        user = userRepository.save(user);
        if (emailChanged || rolesChanged || deactivated) {
            revokeAccess(oldEmail);
        }
        log.info("Usuario actualizado: {}", user.getEmail());
        return userMapper.toDto(user);
    }

    public void resetPassword(UUID id, ResetPasswordRequest request) {
        User user = findUser(id);
        if (user.getDeletedAt() != null) {
            throw new BusinessException("USER_DELETED", "No se puede cambiar la contraseña de un usuario eliminado");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        revokeAccess(user.getEmail());
        log.info("Contraseña restablecida para: {}", user.getEmail());
    }

    public void delete(UUID id, String currentEmail) {
        User user = findUser(id);
        if (user.getDeletedAt() != null) {
            throw new BusinessException("USER_ALREADY_DELETED", "El usuario ya está eliminado");
        }
        if (user.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new BusinessException("SELF_DELETE", "No puedes eliminar tu propia cuenta");
        }
        if (isActiveAdmin(user) && countActiveAdmins() <= 1) {
            throw new BusinessException(
                    "LAST_ADMIN",
                    "No puedes eliminar al último administrador activo");
        }

        user.setDeletedAt(LocalDateTime.now(clock));
        user.setIsActive(false);
        userRepository.save(user);
        revokeAccess(user.getEmail());
        log.info("Usuario eliminado lógicamente: {}", user.getEmail());
    }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", id));
    }

    private Set<UserRole> normalizeRoles(Set<UserRole> roles) {
        if (roles == null || roles.isEmpty()) {
            throw new BusinessException("USER_ROLES_REQUIRED", "El usuario debe tener al menos un rol");
        }
        return new HashSet<>(roles);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isActiveAdmin(User user) {
        return Boolean.TRUE.equals(user.getIsActive()) && user.getRoles().contains(UserRole.ADMIN);
    }

    private long countActiveAdmins() {
        return userRepository.countByRolesContainingAndIsActiveTrueAndDeletedAtIsNull(UserRole.ADMIN);
    }

    /**
     * Expira las sesiones del usuario y elimina sus tokens de remember-me.
     * Se buscan los principales registrados para no depender de la igualdad del
     * objeto {@link UserDetails} después de un cambio de rol.
     */
    private void revokeAccess(String email) {
        String normalized = normalizeEmail(email);
        sessionRegistry.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails details
                        && details.getUsername().equalsIgnoreCase(normalized))
                .forEach(principal -> sessionRegistry.getAllSessions(principal, false)
                        .forEach(SessionInformation::expireNow));
        persistentTokenRepository.removeUserTokens(normalized);
    }
}
