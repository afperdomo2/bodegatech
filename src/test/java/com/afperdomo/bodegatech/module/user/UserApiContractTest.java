package com.afperdomo.bodegatech.module.user;

import com.afperdomo.bodegatech.common.exception.EmailAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.module.user.controller.UserController;
import com.afperdomo.bodegatech.module.user.dto.response.UserDetail;
import com.afperdomo.bodegatech.module.user.dto.response.UserDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserStatsDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserSummaryDto;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserController.class, properties = "app.api-key=test-api-key")
@AutoConfigureMockMvc(addFilters = false)
class UserApiContractTest {

    private static final String BASE_PATH = "/api/users";
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private UserSummaryDto summary() {
        return UserSummaryDto.builder()
                .id(USER_ID)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    private UserDto dto() {
        return UserDto.builder()
                .id(USER_ID)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    private UserDetail detail() {
        return UserDetail.builder()
                .id(USER_ID)
                .name("Ana Pérez")
                .email("ana@example.com")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build();
    }

    private Authentication authentication() {
        return UsernamePasswordAuthenticationToken.authenticated("admin@example.com", null, List.of());
    }

    @Test
    void listReturnsPagedEnvelope() throws Exception {
        when(userService.findAll(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(new PageImpl<>(List.of(summary())));

        mockMvc.perform(get(BASE_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].email").value("ana@example.com"))
                .andExpect(jsonPath("$.data.items[0].roles[0]").value("OPERADOR"));
    }

    @Test
    void statsReturnsCounters() throws Exception {
        when(userService.getStats()).thenReturn(
                UserStatsDto.builder().total(3).active(2).inactive(1).deleted(0).build());

        mockMvc.perform(get(BASE_PATH + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.active").value(2));
    }

    @Test
    void getByIdReturnsDetail() throws Exception {
        when(userService.findById(USER_ID)).thenReturn(detail());

        mockMvc.perform(get(BASE_PATH + "/" + USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(USER_ID.toString()));
    }

    @Test
    void createReturnsCreated() throws Exception {
        when(userService.create(any())).thenReturn(dto());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","email":"ana@example.com","password":"Secret123!","roles":["OPERADOR"],"isActive":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("ana@example.com"));
    }

    @Test
    void createValidatesFieldsAndRoles() throws Exception {
        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.roles").exists());
    }

    @Test
    void createReturnsConflictForDuplicateEmail() throws Exception {
        when(userService.create(any())).thenThrow(new EmailAlreadyExistsException("ana@example.com"));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","email":"ana@example.com","password":"Secret123!","roles":["OPERADOR"]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/email-already-exists"));
    }

    @Test
    void updateReturnsUpdatedUser() throws Exception {
        when(userService.update(any(), any(), anyString())).thenReturn(dto());

        mockMvc.perform(patch(BASE_PATH + "/" + USER_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana Actualizada","roles":["ADMIN"],"isActive":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Ana Pérez"));
    }

    @Test
    void resetPasswordReturnsNoContent() throws Exception {
        doNothing().when(userService).resetPassword(any(), any());

        mockMvc.perform(patch(BASE_PATH + "/" + USER_ID + "/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newPassword":"Nueva123!"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        doNothing().when(userService).delete(any(), anyString());

        mockMvc.perform(delete(BASE_PATH + "/" + USER_ID).principal(authentication()))
                .andExpect(status().isNoContent());
    }

    @Test
    void getReturnsNotFoundProblem() throws Exception {
        when(userService.findById(USER_ID)).thenThrow(new ResourceNotFoundException("Usuario", USER_ID));

        mockMvc.perform(get(BASE_PATH + "/" + USER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/not-found"));
    }
}
