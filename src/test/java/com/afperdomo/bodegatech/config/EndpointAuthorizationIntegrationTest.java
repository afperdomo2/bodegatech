package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Matriz de autorización con sesión real: comprueba que cada rol puede leer lo que
 * le corresponde y recibe 403 en las escrituras que no le pertenecen.
 */
@AutoConfigureMockMvc
class EndpointAuthorizationIntegrationTest extends AbstractPostgresIntegrationSupport {

    private static final String PASSWORD = "Secret123!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private User supervisor;
    private User operator;
    private User consultant;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        admin = saveUser("Admin Authz", "authz-admin-" + suffix + "@example.com", UserRole.ADMIN);
        supervisor = saveUser("Supervisor Authz", "authz-supervisor-" + suffix + "@example.com",
                UserRole.SUPERVISOR);
        operator = saveUser("Operador Authz", "authz-operador-" + suffix + "@example.com",
                UserRole.OPERADOR);
        consultant = saveUser("Consultor Authz", "authz-consultor-" + suffix + "@example.com",
                UserRole.CONSULTOR);
    }

    @Test
    void healthzIsPublic() throws Exception {
        mockMvc.perform(get("/healthz"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @Test
    void operadorCanReadOperationalEndpoints() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(get("/api/products").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/inventories").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/movements").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/summary").session(session)).andExpect(status().isOk());
    }

    @Test
    void operadorCannotWriteCatalog() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(post("/api/products")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Producto no permitido",
                                  "salePrice": 10,
                                  "costPrice": 5,
                                  "categoryId": "%s",
                                  "unitId": "%s"
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/products/" + UUID.randomUUID())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"No permitida\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorCannotAccessReportsOrUsers() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(get("/api/reports/summary").session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorCannotRegisterAdjustments() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "ADJUSTMENT_POS",
                                  "warehouseId": "%s",
                                  "details": [{"productId": "%s", "quantity": 1}]
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorCanAttemptAnEntryButNotAnAdjustment() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "PURCHASE_ENTRY",
                                  "warehouseId": "%s",
                                  "details": [{"productId": "%s", "quantity": 1}]
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void dashboardOmitsInventoryValueForOperador() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(get("/api/dashboard/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kpis.inventoryValue").doesNotExist());
    }

    @Test
    void supervisorCanManageSuppliersButNotMasterDataOrUsers() throws Exception {
        MockHttpSession session = login(supervisor.getEmail());
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/suppliers")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Proveedor authz %s",
                                  "nit": "NIT-%s",
                                  "contactName": "Contacto",
                                  "email": "proveedor-%s@example.com",
                                  "phone": "3000000000",
                                  "address": "Calle 1"
                                }
                                """.formatted(suffix, suffix, suffix)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Categoría authz " + suffix + "\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/products/" + UUID.randomUUID())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void supervisorCanAttemptAProductUpdate() throws Exception {
        MockHttpSession session = login(supervisor.getEmail());

        mockMvc.perform(patch("/api/products/" + UUID.randomUUID())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nuevo nombre\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultorCanReadReportsButCannotWrite() throws Exception {
        MockHttpSession session = login(consultant.getEmail());

        mockMvc.perform(get("/api/reports/summary").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"No permitida\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanManageUsersAndCatalog() throws Exception {
        MockHttpSession session = login(admin.getEmail());

        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Categoría admin " + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void unknownRouteIsDeniedByDefault() throws Exception {
        MockHttpSession session = login(admin.getEmail());

        mockMvc.perform(get("/ruta-inexistente").session(session))
                .andExpect(status().isForbidden());
    }

    private User saveUser(String name, String email, UserRole role) {
        return userRepository.saveAndFlush(User.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .roles(Set.of(role))
                .isActive(true)
                .build());
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","rememberMe":false}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
