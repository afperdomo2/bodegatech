package com.afperdomo.bodegatech.config.openapi;

import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comprueba el documento OpenAPI real: leyenda de roles, iconos en el título y
 * línea de roles añadida a la descripción sin reemplazarla.
 */
@AutoConfigureMockMvc
class OpenApiDocumentationIntegrationTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesRolesLegendAndIcons() throws Exception {
        mockMvc.perform(get("/docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.description").value(
                        org.hamcrest.Matchers.containsString("Roles y acceso")))
                .andExpect(jsonPath("$.paths['/api/products'].get.summary").value(
                        org.hamcrest.Matchers.containsString("(🛡️ 📋 📦 👁️)")))
                .andExpect(jsonPath("$.paths['/api/products'].post.summary").value(
                        org.hamcrest.Matchers.containsString("(🛡️ 📋)")))
                .andExpect(jsonPath("$.paths['/api/products/{id}'].delete.summary").value(
                        org.hamcrest.Matchers.containsString("(🛡️)")))
                .andExpect(jsonPath("$.paths['/api/products'].get.description").value(
                        org.hamcrest.Matchers.containsString("**Roles:** 🛡️ ADMIN")))
                .andExpect(jsonPath("$.paths['/api/reports/summary'].get.description").value(
                        org.hamcrest.Matchers.containsString("📋 SUPERVISOR")))
                .andExpect(jsonPath("$.paths['/api/reports/summary'].get.description").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("OPERADOR"))));
    }
}
