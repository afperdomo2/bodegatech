package com.afperdomo.bodegatech.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

/**
 * Variante de remember-me para una API JSON.
 *
 * <p>La implementación estándar busca el parámetro {@code rememberMe} en el
 * request. Como el login recibe un JSON, el controlador publica el valor en un
 * atributo del request y esta clase lo lee para decidir si emite el token
 * persistente.
 */
public class JsonRememberMeServices extends PersistentTokenBasedRememberMeServices {

    public static final String REMEMBER_ME_ATTRIBUTE =
            JsonRememberMeServices.class.getName() + ".REMEMBER_ME";

    public JsonRememberMeServices(String key,
            UserDetailsService userDetailsService,
            PersistentTokenRepository tokenRepository) {
        super(key, userDetailsService, tokenRepository);
    }

    @Override
    protected boolean rememberMeRequested(HttpServletRequest request, String parameter) {
        return Boolean.TRUE.equals(request.getAttribute(REMEMBER_ME_ATTRIBUTE));
    }
}
