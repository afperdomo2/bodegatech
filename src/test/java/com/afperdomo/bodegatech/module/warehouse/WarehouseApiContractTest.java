package com.afperdomo.bodegatech.module.warehouse;

import com.afperdomo.bodegatech.common.exception.WarehouseCodeAlreadyExistsException;
import com.afperdomo.bodegatech.module.warehouse.controller.WarehouseController;
import com.afperdomo.bodegatech.module.warehouse.dto.response.WarehouseDto;
import com.afperdomo.bodegatech.module.warehouse.service.WarehouseService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link WarehouseController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = WarehouseController.class, properties = "app.api-key=test-api-key")
class WarehouseApiContractTest {

    private static final String BASE_PATH = "/api/warehouses";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WarehouseService warehouseService;

    @Test
    void listWarehousesReturnsPagedEnvelope() throws Exception {
        UUID warehouseId = UUID.randomUUID();
        WarehouseDto dto = WarehouseDto.builder()
                .id(warehouseId)
                .name("Bodega Principal")
                .code("BDG-001")
                .isActive(true)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(warehouseService.findAllWarehouses(any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), pageable, 1));

        mockMvc.perform(get(BASE_PATH).param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].code").value("BDG-001"))
                .andExpect(jsonPath("$.data.currentPage").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void createWarehouseReturnsCreatedEnvelope() throws Exception {
        UUID warehouseId = UUID.randomUUID();
        WarehouseDto dto = WarehouseDto.builder()
                .id(warehouseId)
                .name("Bodega Principal")
                .code("BDG-001")
                .isActive(true)
                .build();

        when(warehouseService.createWarehouse(any())).thenReturn(dto);

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bodega Principal",
                                  "code": "BDG-001",
                                  "location": "Planta 1",
                                  "description": "Bodega principal"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Bodega creada exitosamente"))
                .andExpect(jsonPath("$.data.id").value(warehouseId.toString()))
                .andExpect(jsonPath("$.data.code").value("BDG-001"));
    }

    @Test
    void createWarehouseWithDuplicatedCodeReturnsConflict() throws Exception {
        when(warehouseService.createWarehouse(any()))
                .thenThrow(new WarehouseCodeAlreadyExistsException("BDG-001"));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bodega Principal",
                                  "code": "BDG-001",
                                  "location": "Planta 1",
                                  "description": "Bodega principal"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/conflict"))
                .andExpect(jsonPath("$.detail").value("El código de bodega BDG-001 ya está registrado"));
    }

    @Test
    void getWarehouseReturnsOk() throws Exception {
        UUID warehouseId = UUID.randomUUID();
        WarehouseDto dto = WarehouseDto.builder()
                .id(warehouseId)
                .name("Bodega Principal")
                .code("BDG-001")
                .build();
        when(warehouseService.findWarehouseById(warehouseId)).thenReturn(dto);

        mockMvc.perform(get(BASE_PATH + "/{id}", warehouseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(warehouseId.toString()))
                .andExpect(jsonPath("$.data.code").value("BDG-001"));
    }

    @Test
    void createWarehouseWithInvalidCodeReturnsBadRequest() throws Exception {
        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bodega Principal",
                                  "code": "BDG 001",
                                  "description": "Bodega principal"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.code").exists());

        verify(warehouseService, never()).createWarehouse(any());
    }
}
