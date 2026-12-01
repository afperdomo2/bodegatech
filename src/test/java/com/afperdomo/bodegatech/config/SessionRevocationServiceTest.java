package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionRevocationServiceTest {

    @Mock
    private SessionRegistry sessionRegistry;
    @Mock
    private PersistentTokenRepository persistentTokenRepository;

    private SessionRevocationService service;

    @BeforeEach
    void setUp() {
        service = new SessionRevocationService(sessionRegistry, persistentTokenRepository);
    }

    @Test
    void revokeAllExpiresEverySessionAndRemovesTokens() {
        UserDetails principal = mock(UserDetails.class);
        SessionInformation first = mock(SessionInformation.class);
        SessionInformation second = mock(SessionInformation.class);
        when(principal.getUsername()).thenReturn("ana@example.com");
        when(sessionRegistry.getAllPrincipals()).thenReturn(List.of(principal));
        when(sessionRegistry.getAllSessions(principal, false)).thenReturn(List.of(first, second));

        service.revokeAll("  ANA@Example.COM  ");

        verify(first).expireNow();
        verify(second).expireNow();
        verify(persistentTokenRepository).removeUserTokens("ana@example.com");
    }

    @Test
    void revokeOthersKeepsTheCurrentSession() {
        UserDetails principal = mock(UserDetails.class);
        SessionInformation current = mock(SessionInformation.class);
        SessionInformation other = mock(SessionInformation.class);
        when(principal.getUsername()).thenReturn("ana@example.com");
        when(current.getSessionId()).thenReturn("session-1");
        when(other.getSessionId()).thenReturn("session-2");
        when(sessionRegistry.getAllPrincipals()).thenReturn(List.of(principal));
        when(sessionRegistry.getAllSessions(principal, false)).thenReturn(List.of(current, other));

        service.revokeOthers("ana@example.com", "session-1");

        verify(current, never()).expireNow();
        verify(other).expireNow();
        verify(persistentTokenRepository).removeUserTokens("ana@example.com");
    }

    @Test
    void ignoresPrincipalsThatAreNotUserDetails() {
        when(sessionRegistry.getAllPrincipals()).thenReturn(List.of("otro-principal"));

        service.revokeAll(null);

        verify(persistentTokenRepository).removeUserTokens("");
    }
}
