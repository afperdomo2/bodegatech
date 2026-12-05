package com.afperdomo.bodegatech.module.auth;

import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba el límite por IP con el filtro real dentro de la cadena de seguridad.
 *
 * <p>Se baja el límite a 2 para no encadenar diez peticiones. La tercera recibe 429 del
 * filtro, antes de llegar al controlador, y conserva la cabecera CORS.
 */
@SpringBootTest(properties = {
        "app.rate-limit.login-per-minute=2",
        "app.rate-limit.register-per-minute=2"
})
@AutoConfigureMockMvc
class RateLimitIntegrationTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginBurstFromOneIpIsRejectedWithRetryAfter() throws Exception {
        for (int attempt = 1; attempt <= 2; attempt++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"rate-limit-%d@example.com","password":"mala"}
                                    """.formatted(attempt)))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"rate-limit-3@example.com","password":"mala"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:4200"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/too-many-requests"))
                .andExpect(jsonPath("$.instance").value("/api/auth/login"));
    }
}
