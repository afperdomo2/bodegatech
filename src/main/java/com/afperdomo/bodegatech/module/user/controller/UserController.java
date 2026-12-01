package com.afperdomo.bodegatech.module.user.controller;

import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.util.Pagination;
import com.afperdomo.bodegatech.common.util.Sorting;
import com.afperdomo.bodegatech.module.user.dto.request.CreateUserRequest;
import com.afperdomo.bodegatech.module.user.dto.request.ResetPasswordRequest;
import com.afperdomo.bodegatech.module.user.dto.request.UpdateUserRequest;
import com.afperdomo.bodegatech.module.user.dto.response.UserDetail;
import com.afperdomo.bodegatech.module.user.dto.response.UserDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserStatsDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserSummaryDto;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Usuarios", description = "Administración de usuarios. Solo accesible para ADMIN.")
@SecurityRequirement(name = "sessionAuth")
public class UserController {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("name", "email", "lastLoginAt", "createdAt", "isActive");

    private final UserService userService;

    @GetMapping
    @Operation(summary = "Listar usuarios", description = "Listado paginado con filtros de estado, rol y búsqueda.")
    public ResponseEntity<ApiResponse<PagedResponse<UserSummaryDto>>> listUsers(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtro por estado: true=activos, false=inactivos, null=todos")
            @RequestParam(name = "isActive", required = false) Boolean isActive,
            @RequestParam(name = "role", required = false) UserRole role,
            @RequestParam(name = "q", required = false) String search,
            @RequestParam(name = "deleted", defaultValue = "false") boolean deletedOnly) {

        Pageable pageable = Pagination.toPageable(page, size,
                Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<UserSummaryDto> result = userService.findAll(pageable, isActive, role, search, deletedOnly);
        return ResponseEntity.ok(ApiResponse.success("Usuarios obtenidos exitosamente", new PagedResponse<>(result)));
    }

    @GetMapping("/stats")
    @Operation(summary = "Estadísticas de usuarios")
    public ResponseEntity<ApiResponse<UserStatsDto>> getStats() {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", userService.getStats()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener usuario por ID")
    public ResponseEntity<ApiResponse<UserDetail>> getUser(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Usuario obtenido exitosamente", userService.findById(id)));
    }

    @PostMapping
    @Operation(summary = "Crear usuario", description = "Crea una cuenta con uno o más roles.")
    public ResponseEntity<ApiResponse<UserDto>> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserDto result = userService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Usuario creado exitosamente", result));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar usuario", description = "Actualiza datos, roles o estado. El administrador no puede cambiar su propio rol ni desactivarse.")
    public ResponseEntity<ApiResponse<UserDto>> updateUser(
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication) {
        UserDto result = userService.update(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Usuario actualizado exitosamente", result));
    }

    @PatchMapping("/{id}/password")
    @Operation(summary = "Restablecer contraseña", description = "Cambia la contraseña y revoca las sesiones del usuario.")
    public ResponseEntity<Void> resetPassword(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar usuario", description = "Borrado lógico: conserva el historial y revoca el acceso.")
    public ResponseEntity<Void> deleteUser(
            @PathVariable("id") UUID id,
            Authentication authentication) {
        userService.delete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
