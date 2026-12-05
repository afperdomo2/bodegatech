package com.afperdomo.bodegatech.module.auth.controller;

import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.config.openapi.AccessScope;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.auth.dto.request.ChangePasswordRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.LoginRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.RegisterRequest;
import com.afperdomo.bodegatech.module.auth.dto.request.UpdateProfileRequest;
import com.afperdomo.bodegatech.module.auth.dto.response.AuthUserDto;
import com.afperdomo.bodegatech.module.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Registro, inicio y cierre de sesión")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @SecurityRequirements
    @ApiAccess(scope = AccessScope.PUBLIC)
    @Operation(
            summary = "Registrar una cuenta",
            description = "Crea una cuenta con rol OPERADOR. El rol no se acepta desde el cliente.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Cuenta creada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Registro deshabilitado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email ya registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "Demasiadas peticiones desde la misma IP (cabecera Retry-After)")
    })
    public ResponseEntity<ApiResponse<AuthUserDto>> register(
            @Valid @RequestBody RegisterRequest request) {
        AuthUserDto user = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Cuenta creada exitosamente", user));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @ApiAccess(scope = AccessScope.PUBLIC)
    @Operation(
            summary = "Iniciar sesión",
            description = "Valida las credenciales y crea la sesión HTTP. Si rememberMe es true, "
                    + "emite además un token persistente para mantener la sesión iniciada.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Sesión iniciada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Credenciales inválidas"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Cuenta desactivada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "Demasiados intentos o peticiones (cabecera Retry-After)")
    })
    public ResponseEntity<ApiResponse<AuthUserDto>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthUserDto user = authService.login(request, httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.success("Sesión iniciada exitosamente", user));
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "sessionAuth")
    @ApiAccess(scope = AccessScope.AUTHENTICATED)
    @Operation(summary = "Usuario autenticado", description = "Devuelve el usuario de la sesión actual.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Usuario autenticado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Sin sesión")
    })
    public ResponseEntity<ApiResponse<AuthUserDto>> me(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(authService.me(authentication)));
    }

    @PatchMapping("/me")
    @SecurityRequirement(name = "sessionAuth")
    @ApiAccess(scope = AccessScope.AUTHENTICATED)
    @Operation(
            summary = "Actualizar mi perfil",
            description = "Actualiza el nombre del usuario autenticado. Email y roles solo los cambia un administrador.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Perfil actualizado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Sin sesión")
    })
    public ResponseEntity<ApiResponse<AuthUserDto>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                "Perfil actualizado exitosamente",
                authService.updateProfile(request, authentication)));
    }

    @PatchMapping("/password")
    @SecurityRequirement(name = "sessionAuth")
    @ApiAccess(scope = AccessScope.AUTHENTICATED)
    @Operation(
            summary = "Cambiar mi contraseña",
            description = "Verifica la contraseña actual, guarda la nueva y cierra las demás sesiones y tokens de remember-me.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Contraseña actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Sin sesión"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Contraseña actual incorrecta o igual a la nueva")
    })
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest,
            Authentication authentication) {
        HttpSession session = httpRequest.getSession(false);
        authService.changePassword(
                request,
                authentication,
                session == null ? null : session.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    @SecurityRequirement(name = "sessionAuth")
    @ApiAccess(scope = AccessScope.AUTHENTICATED)
    @Operation(summary = "Cerrar sesión", description = "Invalida la sesión y revoca el token de remember-me.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Sesión cerrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Sin sesión")
    })
    public ResponseEntity<Void> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            Authentication authentication) {
        authService.logout(httpRequest, httpResponse, authentication);
        return ResponseEntity.noContent().build();
    }
}
