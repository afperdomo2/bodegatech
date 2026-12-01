package com.afperdomo.bodegatech.module.user;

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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class UserSecurityIntegrationTest extends AbstractPostgresIntegrationSupport {

    private static final String PASSWORD = "Secret123!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private User operator;

    @BeforeEach
    void setUp() {
        admin = saveUser("Admin Test", "admin-users@example.com", UserRole.ADMIN);
        operator = saveUser("Operador Test", "operator-users@example.com", UserRole.OPERADOR);
    }

    @Test
    void anonymousRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void operatorCannotAccessUserAdministration() throws Exception {
        MockHttpSession session = login(operator.getEmail());

        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/forbidden"));
    }

    @Test
    void adminCanListAndCreateUsers() throws Exception {
        MockHttpSession session = login(admin.getEmail());

        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/users")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nuevo Operador","email":"nuevo-users@example.com","password":"Secret123!","roles":["OPERADOR"],"isActive":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("nuevo-users@example.com"))
                .andExpect(jsonPath("$.data.roles[0]").value("OPERADOR"));
    }

    @Test
    void deactivatingUserRevokesExistingSession() throws Exception {
        MockHttpSession adminSession = login(admin.getEmail());
        MockHttpSession operatorSession = login(operator.getEmail());

        mockMvc.perform(patch("/api/users/" + operator.getId())
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"isActive":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(get("/api/auth/me").session(operatorSession))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotChangeOwnRoleOrDeactivate() throws Exception {
        MockHttpSession session = login(admin.getEmail());

        mockMvc.perform(patch("/api/users/" + admin.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roles":["OPERADOR"]}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/users/" + admin.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"isActive":false}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/users/" + admin.getId())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isConflict());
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
