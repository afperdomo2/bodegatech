package com.afperdomo.bodegatech.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * Configuración web de CORS e interceptores.
 *
 * <p>El bean {@link CorsConfigurationSource} lo consume Spring Security; así la
 * cadena de seguridad y MVC comparten exactamente la misma política y no se
 * duplican cabeceras CORS.
 */
@Configuration
@ConfigurationProperties(prefix = "app.cors")
@Getter
@Setter
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private ApiKeyInterceptor apiKeyInterceptor;

    private String allowedOrigins;

    private String allowedMethods;

    private String allowedHeaders;

    private boolean allowCredentials;

    private long maxAge;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(splitAndTrim(allowedOrigins));
        configuration.setAllowedMethods(splitAndTrim(allowedMethods));
        configuration.setAllowedHeaders(splitAndTrim(allowedHeaders));
        configuration.setAllowCredentials(allowCredentials);
        configuration.setMaxAge(maxAge);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Solo aplica a endpoints internos de Lambda — no afecta otros endpoints
        registry.addInterceptor(apiKeyInterceptor)
                .addPathPatterns("/api/product-images/*/processed");
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new SortDirectionConverter());
    }

    private List<String> splitAndTrim(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }
}
