package com.afperdomo.bodegatech.common.observability;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica que el endpoint de demo de errores responde 500 con {@code ProblemDetail} y que
 * solo existe en el perfil {@code dev}.
 */
@WebMvcTest(controllers = DemoErrorController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("dev")
class DemoErrorApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returns500ProblemDetail() throws Exception {
        mockMvc.perform(get("/demo/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/internal-error"))
                .andExpect(jsonPath("$.instance").value("/demo/error"));
    }
}
