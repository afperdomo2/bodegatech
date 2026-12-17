package com.afperdomo.bodegatech.module.inventorymovement;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.module.inventorymovement.controller.InventoryMovementController;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementDto;
import com.afperdomo.bodegatech.module.inventorymovement.service.InventoryMovementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link InventoryMovementController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = InventoryMovementController.class, properties = "app.api-key=test-api-key")
class InventoryMovementApiContractTest {

    private static final String BASE_PATH = "/api/movements";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryMovementService movementService;

    @Test
    void createMovementReturnsCreatedEnvelope() throws Exception {
        UUID movementId = UUID.randomUUID();
        InventoryMovementDto dto = InventoryMovementDto.builder()
                .id(movementId)
                .type("PURCHASE_ENTRY")
                .referenceDocument("FAC-001")
                .detailCount(1)
                .details(List.of())
                .build();

        when(movementService.createMovement(any())).thenReturn(dto);

        String body = """
                {
                  "type": "PURCHASE_ENTRY",
                  "warehouseId": "%s",
                  "referenceDocument": "FAC-001",
                  "details": [
                    {"productId": "%s", "quantity": 5}
                  ]
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Movimiento de inventario creado exitosamente"))
                .andExpect(jsonPath("$.data.id").value(movementId.toString()))
                .andExpect(jsonPath("$.data.type").value("PURCHASE_ENTRY"));
    }

    @Test
    void createMovementWithInsufficientStockReturnsConflict() throws Exception {
        when(movementService.createMovement(any()))
                .thenThrow(new BusinessException("INSUFFICIENT_STOCK",
                        "Stock insuficiente para el producto 'Laptop Dell' en bodega 'Bodega Principal'. Disponible: 2, solicitado: 5"));

        String body = """
                {
                  "type": "SALE_EXIT",
                  "warehouseId": "%s",
                  "details": [
                    {"productId": "%s", "quantity": 5}
                  ]
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/conflict"))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("Stock insuficiente")));
    }

    @Test
    void createMovementWithoutIdempotencyKeyReturnsBadRequest() throws Exception {
        String body = """
                {
                  "type": "PURCHASE_ENTRY",
                  "warehouseId": "%s",
                  "details": [{"productId": "%s", "quantity": 1}]
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors['Idempotency-Key']").exists());

        verify(movementService, never()).createMovement(any());
    }

    @Test
    void createMovementWithMalformedIdempotencyKeyReturnsBadRequest() throws Exception {
        String body = """
                {
                  "type": "PURCHASE_ENTRY",
                  "warehouseId": "%s",
                  "details": [{"productId": "%s", "quantity": 1}]
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .header("Idempotency-Key", "no vale con espacios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['Idempotency-Key']").exists());

        verify(movementService, never()).createMovement(any());
    }

    @Test
    void getMovementReturnsDetail() throws Exception {
        UUID movementId = UUID.randomUUID();
        InventoryMovementDto dto = InventoryMovementDto.builder()
                .id(movementId)
                .type("PURCHASE_ENTRY")
                .detailCount(0)
                .details(List.of())
                .build();
        when(movementService.findById(movementId)).thenReturn(dto);

        mockMvc.perform(get(BASE_PATH + "/{id}", movementId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(movementId.toString()))
                .andExpect(jsonPath("$.data.type").value("PURCHASE_ENTRY"));
    }

    @Test
    void listMovementsForwardsSearchTerm() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(movementService.findAll(any(), eq("fac-001")))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        mockMvc.perform(get(BASE_PATH).param("q", "fac-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        verify(movementService).findAll(any(), eq("fac-001"));
    }

    @Test
    void createMovementWithTooLongObservationsReturnsBadRequest() throws Exception {
        String body = """
                {
                  "type": "PURCHASE_ENTRY",
                  "warehouseId": "%s",
                  "observations": "%s",
                  "details": [{"productId": "%s", "quantity": 1}]
                }
                """.formatted(UUID.randomUUID(), "o".repeat(2001), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .header("Idempotency-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.observations").exists());

        verify(movementService, never()).createMovement(any());
    }
}
