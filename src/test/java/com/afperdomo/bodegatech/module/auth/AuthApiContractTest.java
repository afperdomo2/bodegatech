package com.afperdomo.bodegatech.module.auth;

import com.afperdomo.bodegatech.common.exception.AccountLockedException;
import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.EmailAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.RegistrationDisabledException;
import com.afperdomo.bodegatech.module.auth.controller.AuthController;
import com.afperdomo.bodegatech.module.auth.dto.response.AuthUserDto;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = "app.api-key=test-api-key")
@AutoConfigureMockMvc(addFilters = false)
class AuthApiContractTest {

    private static final String BASE_PATH = "/api/auth";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    private AuthUserDto userDto() {
        return AuthUserDto.builder()
                .id(UUID.randomUUID())
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(java.util.Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    @Test
    void registerReturnsCreatedEnvelope() throws Exception {
        when(authService.register(any())).thenReturn(userDto());

        mockMvc.perform(post(BASE_PATH + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana Pérez","email":"ana@example.com","password":"Secret123!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Cuenta creada exitosamente"))
                .andExpect(jsonPath("$.data.email").value("ana@example.com"))
                .andExpect(jsonPath("$.data.roles[0]").value("OPERADOR"));
    }

    @Test
    void loginWithGetReturnsMethodNotAllowed() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("Allow", "POST"))
                .andExpect(jsonPath("$.type")
                        .value("https://bodegatech.com/errors/method-not-allowed"));
    }

    @Test
    void loginWithUnsupportedContentTypeReturnsProblemDetail() throws Exception {
        mockMvc.perform(post(BASE_PATH + "/login")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("no-es-json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type")
                        .value("https://bodegatech.com/errors/unsupported-media-type"));
    }

    @Test
    void registerReturnsValidationProblemForMissingFields() throws Exception {
        mockMvc.perform(post(BASE_PATH + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/validation-error"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void registerReturnsConflictWhenEmailAlreadyExists() throws Exception {
        when(authService.register(any())).thenThrow(new EmailAlreadyExistsException("ana@example.com"));

        mockMvc.perform(post(BASE_PATH + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","email":"ana@example.com","password":"Secret123!"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/email-already-exists"))
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void registerReturnsForbiddenWhenRegistrationIsDisabled() throws Exception {
        when(authService.register(any())).thenThrow(new RegistrationDisabledException());

        mockMvc.perform(post(BASE_PATH + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","email":"ana@example.com","password":"Secret123!"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/registration-disabled"));
    }

    @Test
    void loginReturnsOkEnvelope() throws Exception {
        when(authService.login(any(), any(), any())).thenReturn(userDto());

        mockMvc.perform(post(BASE_PATH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"Secret123!","rememberMe":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Sesión iniciada exitosamente"))
                .andExpect(jsonPath("$.data.email").value("ana@example.com"));
    }

    @Test
    void loginReturnsUnauthorizedOnBadCredentials() throws Exception {
        when(authService.login(any(), any(), any())).thenThrow(new BadCredentialsException("bad"));

        mockMvc.perform(post(BASE_PATH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/invalid-credentials"));
    }

    @Test
    void loginReturnsTooManyRequestsWhenTheAccountIsLocked() throws Exception {
        when(authService.login(any(), any(), any()))
                .thenThrow(new AccountLockedException(42));

        mockMvc.perform(post(BASE_PATH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"wrong"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "42"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type")
                        .value("https://bodegatech.com/errors/too-many-requests"))
                .andExpect(jsonPath("$.title").value("Demasiadas solicitudes"))
                .andExpect(jsonPath("$.detail").value(
                        "Demasiados intentos fallidos. Inténtalo de nuevo en 42 segundos."));
    }

    @Test
    void meReturnsAuthenticatedUser() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(authService.me(any(Authentication.class))).thenReturn(userDto());

        mockMvc.perform(get(BASE_PATH + "/me").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("ana@example.com"));
    }

    @Test
    void logoutReturnsNoContent() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        doNothing().when(authService).logout(any(), any(), any());

        mockMvc.perform(post(BASE_PATH + "/logout").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void updateProfileReturnsUpdatedEnvelope() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        when(authService.updateProfile(any(), any(Authentication.class))).thenReturn(userDto());

        mockMvc.perform(patch(BASE_PATH + "/me")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana Pérez"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Perfil actualizado exitosamente"))
                .andExpect(jsonPath("$.data.email").value("ana@example.com"));
    }

    @Test
    void updateProfileReturnsValidationProblemForEmptyName() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());

        mockMvc.perform(patch(BASE_PATH + "/me")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void changePasswordReturnsNoContent() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        doNothing().when(authService).changePassword(any(), any(Authentication.class), any());

        mockMvc.perform(patch(BASE_PATH + "/password")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Actual123!","newPassword":"Nueva123!"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void changePasswordReturnsValidationProblemWhenFieldsAreMissing() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());

        mockMvc.perform(patch(BASE_PATH + "/password")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.currentPassword").exists())
                .andExpect(jsonPath("$.errors.newPassword").exists());
    }

    @Test
    void changePasswordReturnsConflictWhenCurrentPasswordIsWrong() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        org.mockito.Mockito.doThrow(new BusinessException(
                        "INVALID_CURRENT_PASSWORD", "La contraseña actual no es correcta"))
                .when(authService).changePassword(any(), any(Authentication.class), any());

        mockMvc.perform(patch(BASE_PATH + "/password")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Mala123!","newPassword":"Nueva123!"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/conflict"))
                .andExpect(jsonPath("$.detail").value("La contraseña actual no es correcta"));
    }

    @Test
    void changePasswordReturnsValidationProblemWhenCurrentPasswordIsTooLong() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken
                .authenticated("ana@example.com", null, List.of());
        String body = """
                {"currentPassword":"%s","newPassword":"Nueva123!"}
                """.formatted("a".repeat(73));

        mockMvc.perform(patch(BASE_PATH + "/password")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.currentPassword").exists());
    }
}
