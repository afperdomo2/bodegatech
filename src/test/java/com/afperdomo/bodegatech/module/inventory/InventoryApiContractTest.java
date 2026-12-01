package com.afperdomo.bodegatech.module.inventory;

import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.module.inventory.controller.InventoryController;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventorySummaryDto;
import com.afperdomo.bodegatech.module.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link InventoryController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = InventoryController.class, properties = "app.api-key=test-api-key")
class InventoryApiContractTest {

    private static final String BASE_PATH = "/api/inventories";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @Test
    void listInventoriesWithFiltersReturnsPagedEnvelope() throws Exception {
        UUID inventoryId = UUID.randomUUID();
        InventorySummaryDto dto = InventorySummaryDto.builder()
                .id(inventoryId)
                .productName("Laptop Dell")
                .warehouseName("Bodega Principal")
                .quantity(new BigDecimal("10.0000"))
                .reservedQuantity(new BigDecimal("2.0000"))
                .availableQuantity(new BigDecimal("8.0000"))
                .isLowStock(true)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(inventoryService.findAll(any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), pageable, 1));

        mockMvc.perform(get(BASE_PATH)
                        .param("page", "1")
                        .param("size", "10")
                        .param("warehouseId", UUID.randomUUID().toString())
                        .param("lowStock", "true"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].productName").value("Laptop Dell"))
                .andExpect(jsonPath("$.data.items[0].availableQuantity").value(8.0))
                .andExpect(jsonPath("$.data.currentPage").value(1));
    }

    @Test
    void listInventoriesForwardsSearchTerm() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(inventoryService.findAll(any(), any(), any(), any(), eq("laptop")))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        mockMvc.perform(get(BASE_PATH).param("q", "laptop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        verify(inventoryService).findAll(any(), any(), any(), any(), eq("laptop"));
    }

    @Test
    void getUnknownInventoryReturnsNotFound() throws Exception {
        UUID inventoryId = UUID.randomUUID();
        when(inventoryService.findById(inventoryId))
                .thenThrow(new ResourceNotFoundException("Inventario", inventoryId));

        mockMvc.perform(get(BASE_PATH + "/{id}", inventoryId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/not-found"))
                .andExpect(jsonPath("$.detail").value(
                        "Inventario con ID '" + inventoryId + "' no fue encontrado"));
    }

    @Test
    void getInventoryReturnsDetail() throws Exception {
        UUID inventoryId = UUID.randomUUID();
        InventoryDto dto = InventoryDto.builder()
                .id(inventoryId)
                .quantity(new BigDecimal("10.0000"))
                .reservedQuantity(new BigDecimal("3.0000"))
                .availableQuantity(new BigDecimal("7.0000"))
                .build();
        when(inventoryService.findById(inventoryId)).thenReturn(dto);

        mockMvc.perform(get(BASE_PATH + "/{id}", inventoryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(inventoryId.toString()))
                .andExpect(jsonPath("$.data.availableQuantity").value(7.0));
    }
}
