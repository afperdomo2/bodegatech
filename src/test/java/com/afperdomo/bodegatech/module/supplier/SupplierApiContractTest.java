package com.afperdomo.bodegatech.module.supplier;

import com.afperdomo.bodegatech.common.exception.NitAlreadyExistsException;
import com.afperdomo.bodegatech.module.supplier.controller.SupplierController;
import com.afperdomo.bodegatech.module.supplier.dto.response.SupplierDto;
import com.afperdomo.bodegatech.module.supplier.service.SupplierService;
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
 * Tests de contrato HTTP de {@link SupplierController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = SupplierController.class, properties = "app.api-key=test-api-key")
class SupplierApiContractTest {

    private static final String BASE_PATH = "/api/suppliers";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SupplierService supplierService;

    @Test
    void listSuppliersReturnsPagedEnvelope() throws Exception {
        UUID supplierId = UUID.randomUUID();
        SupplierDto dto = SupplierDto.builder()
                .id(supplierId)
                .name("Proveedor ABC")
                .nit("900123456")
                .isActive(true)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(supplierService.findAllSuppliers(any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), pageable, 1));

        mockMvc.perform(get(BASE_PATH).param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].nit").value("900123456"))
                .andExpect(jsonPath("$.data.currentPage").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void createSupplierReturnsCreatedEnvelope() throws Exception {
        UUID supplierId = UUID.randomUUID();
        SupplierDto dto = SupplierDto.builder()
                .id(supplierId)
                .name("Proveedor ABC")
                .nit("900123456")
                .isActive(true)
                .build();

        when(supplierService.createSupplier(any())).thenReturn(dto);

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Proveedor ABC",
                                  "nit": "900123456",
                                  "contactName": "Ana Pérez",
                                  "email": "ana@proveedor.com",
                                  "phone": "3001234567",
                                  "address": "Calle 1 # 2-3"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Proveedor creado exitosamente"))
                .andExpect(jsonPath("$.data.id").value(supplierId.toString()))
                .andExpect(jsonPath("$.data.nit").value("900123456"));
    }

    @Test
    void createSupplierWithDuplicatedNitReturnsConflict() throws Exception {
        when(supplierService.createSupplier(any()))
                .thenThrow(new NitAlreadyExistsException("900123456"));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Proveedor ABC",
                                  "nit": "900123456",
                                  "contactName": "Ana Pérez",
                                  "email": "ana@proveedor.com",
                                  "phone": "3001234567",
                                  "address": "Calle 1 # 2-3"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/conflict"))
                .andExpect(jsonPath("$.detail").value("El NIT 900123456 ya está registrado"));
    }

    @Test
    void getSupplierReturnsOk() throws Exception {
        UUID supplierId = UUID.randomUUID();
        SupplierDto dto = SupplierDto.builder()
                .id(supplierId)
                .name("Proveedor ABC")
                .nit("900123456")
                .build();
        when(supplierService.findSupplierById(supplierId)).thenReturn(dto);

        mockMvc.perform(get(BASE_PATH + "/{id}", supplierId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(supplierId.toString()))
                .andExpect(jsonPath("$.data.nit").value("900123456"));
    }

    @Test
    void createSupplierWithTooLongPhoneReturnsBadRequest() throws Exception {
        String body = """
                {
                  "name": "Proveedor ABC",
                  "nit": "900123456",
                  "contactName": "Ana Pérez",
                  "email": "ana@proveedor.com",
                  "phone": "%s",
                  "address": "Calle 1 # 2-3"
                }
                """.formatted("3".repeat(31));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.phone").exists());

        verify(supplierService, never()).createSupplier(any());
    }
}
