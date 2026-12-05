package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.common.idempotency.IdempotencyFilter;
import com.afperdomo.bodegatech.common.idempotency.IdempotencyKeyRepository;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.web.authentication.session.SessionAuthenticationException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.CompositeLogoutHandler;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Configuración de seguridad de la API.
 *
 * <p>La autenticación es por sesión HTTP (`BODEGATECH_SESSION`) y, opcionalmente,
 * por un token persistente de remember-me. No se emiten JWT. La autorización por
 * rol se aplica con {@code @PreAuthorize} en cada endpoint (ver ADR-0020).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public static PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(SessionRegistry sessionRegistry) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry)));
    }

    @Bean
    public PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
        repository.setDataSource(dataSource);
        repository.setCreateTableOnStartup(false);
        return repository;
    }

    @Bean
    public JsonRememberMeServices rememberMeServices(
            @Value("${app.security.remember-me-key}") String key,
            @Value("${app.security.remember-me-validity-days:30}") long validityDays,
            @Value("${app.security.remember-me-cookie-name:BODEGATECH_REMEMBER_ME}") String cookieName,
            @Value("${app.security.remember-me-secure-cookie:false}") boolean secureCookie,
            UserDetailsService userDetailsService,
            PersistentTokenRepository persistentTokenRepository) {

        JsonRememberMeServices services = new JsonRememberMeServices(
                key, userDetailsService, persistentTokenRepository);
        services.setAlwaysRemember(false);
        services.setCookieName(cookieName);
        services.setUseSecureCookie(secureCookie);
        services.setCookieCustomizer(cookie -> cookie.setAttribute("SameSite", "Lax"));
        services.setTokenValiditySeconds(Math.toIntExact(Duration.ofDays(validityDays).toSeconds()));
        return services;
    }

    @Bean
    public LogoutHandler logoutHandler() {
        return new CompositeLogoutHandler(
                new SecurityContextLogoutHandler(),
                new CookieClearingLogoutHandler("BODEGATECH_SESSION"));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            CorsConfigurationSource corsConfigurationSource,
            SecurityContextRepository securityContextRepository,
            RememberMeServices rememberMeServices,
            SessionRegistry sessionRegistry,
            RateLimitProperties rateLimitProperties,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper,
            IdempotencyKeyRepository idempotencyKeyRepository,
            UserRepository userRepository,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver,
            Clock clock,
            @Value("${app.security.csrf-cookie-domain:}") String csrfCookieDomain) throws Exception {

        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookieCustomizer(cookie -> {
            cookie.sameSite("Lax");
            if (csrfCookieDomain != null && !csrfCookieDomain.isBlank()) {
                cookie.domain(csrfCookieDomain);
            }
        });

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // Después de CORS y antes de autenticar: el 429 conserva las cabeceras CORS.
                .addFilterBefore(
                        new RateLimitFilter(rateLimitProperties, clientIpResolver, objectMapper),
                        UsernamePasswordAuthenticationFilter.class)
                // Después de autorizar: el filtro necesita el usuario autenticado y la CSRF ya validada.
                .addFilterAfter(
                        new IdempotencyFilter(idempotencyKeyRepository, userRepository,
                                handlerExceptionResolver, clock),
                        AuthorizationFilter.class)
                .csrf(csrf -> csrf
                        .spa()
                        .csrfTokenRepository(csrfTokenRepository)
                        .ignoringRequestMatchers(
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/product-images/*/processed"))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .requestCache(requestCache -> requestCache.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredSessionStrategy(event -> authenticationEntryPoint.commence(
                                event.getRequest(),
                                event.getResponse(),
                                new SessionAuthenticationException("Sesión expirada"))))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/register").permitAll()
                        .requestMatchers("/api/product-images/*/processed").permitAll()
                        .requestMatchers(
                                // Actuator vive en el puerto de management (127.0.0.1); en el
                                // puerto de la API estas rutas no existen y responden 404.
                                "/actuator/**",
                                "/healthz",
                                "/docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/webjars/**",
                                // Solo existe con el perfil dev; en el resto de perfiles la ruta no existe.
                                "/demo/**")
                        .permitAll()
                        .requestMatchers("/api/**").authenticated()
                        // Deny by default: lo que no está en la lista blanca no se sirve.
                        .anyRequest().denyAll())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .rememberMe(remember -> remember.rememberMeServices(rememberMeServices))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);

        return http.build();
    }
}
