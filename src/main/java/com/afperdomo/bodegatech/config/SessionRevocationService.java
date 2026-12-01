package com.afperdomo.bodegatech.config;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Revoca sesiones y tokens persistentes de un usuario.
 *
 * <p>Se usa al desactivar/eliminar una cuenta, cambiar su rol o email y al
 * cambiar la contraseña. En el autoservicio de contraseña se conserva la sesión
 * actual y se cierran las demás.
 */
@Service
@RequiredArgsConstructor
public class SessionRevocationService {

    private final SessionRegistry sessionRegistry;
    private final PersistentTokenRepository persistentTokenRepository;

    public void revokeAll(String email) {
        expireSessions(email, null);
        persistentTokenRepository.removeUserTokens(normalize(email));
    }

    public void revokeOthers(String email, String currentSessionId) {
        expireSessions(email, currentSessionId);
        persistentTokenRepository.removeUserTokens(normalize(email));
    }

    private void expireSessions(String email, String currentSessionId) {
        String normalized = normalize(email);
        sessionRegistry.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails details
                        && details.getUsername().equalsIgnoreCase(normalized))
                .forEach(principal -> sessionRegistry.getAllSessions(principal, false).stream()
                        .filter(session -> currentSessionId == null
                                || !session.getSessionId().equals(currentSessionId))
                        .forEach(SessionInformation::expireNow));
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
