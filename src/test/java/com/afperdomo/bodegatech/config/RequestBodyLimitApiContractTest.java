package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.module.auth.controller.AuthController;
import com.afperdomo.bodegatech.module.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comprueba con el contexto web real (filtros incluidos) que un cuerpo mayor que el límite
 * se corta antes de llegar al controlador y responde 413 en formato RFC 9457.
 */
@WebMvcTest(controllers = AuthController.class, properties = "app.api-key=test-api-key")
@Import(RequestBodyLimitFilter.class)
class RequestBodyLimitApiContractTest {

    private static final int OVERSIZED_BODY = (int) RequestBodyLimitFilter.MAX_BODY_BYTES + 1;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void oversizedBodyReturns413ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new byte[OVERSIZED_BODY]))
                .andExpect(status().isContentTooLarge())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type")
                        .value("https://bodegatech.com/errors/payload-too-large"))
                .andExpect(jsonPath("$.status").value(413));
    }
}
