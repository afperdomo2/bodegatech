package com.afperdomo.bodegatech.module.unit;

import com.afperdomo.bodegatech.module.unit.controller.MeasurementUnitController;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDetail;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitRelatedDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitSummaryDto;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.service.MeasurementUnitService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link MeasurementUnitController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = MeasurementUnitController.class, properties = "app.api-key=test-api-key")
class MeasurementUnitApiContractTest {

    private static final String BASE_PATH = "/api/units";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MeasurementUnitService unitService;

    @Test
    void listUnitsReturnsPagedEnvelope() throws Exception {
        UUID unitId = UUID.randomUUID();
        MeasurementUnitSummaryDto dto = MeasurementUnitSummaryDto.builder()
                .id(unitId)
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isActive(true)
                .isBaseUnit(true)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(unitService.findAllUnits(any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), pageable, 1));

        mockMvc.perform(get(BASE_PATH).param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].name").value("Kilogramo"))
                .andExpect(jsonPath("$.data.items[0].type").value("MASS"))
                .andExpect(jsonPath("$.data.currentPage").value(1));
    }

    @Test
    void createUnitReturnsCreatedEnvelope() throws Exception {
        UUID unitId = UUID.randomUUID();
        MeasurementUnitDto dto = MeasurementUnitDto.builder()
                .id(unitId)
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isBaseUnit(true)
                .build();

        when(unitService.createUnit(any())).thenReturn(dto);

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Kilogramo",
                                  "abbreviation": "kg",
                                  "type": "MASS",
                                  "isBaseUnit": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Unidad de medida creada exitosamente"))
                .andExpect(jsonPath("$.data.id").value(unitId.toString()))
                .andExpect(jsonPath("$.data.type").value("MASS"));
    }

    @Test
    void getRelatedUnitsReturnsList() throws Exception {
        UUID baseUnitId = UUID.randomUUID();
        MeasurementUnitRelatedDto dto = MeasurementUnitRelatedDto.builder()
                .id(UUID.randomUUID())
                .name("Gramo")
                .abbreviation("g")
                .conversionFactor(new BigDecimal("0.001"))
                .build();

        when(unitService.findRelatedUnits(baseUnitId)).thenReturn(List.of(dto));

        mockMvc.perform(get(BASE_PATH + "/{id}/related", baseUnitId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].name").value("Gramo"))
                .andExpect(jsonPath("$.data[0].conversionFactor").value(0.001));
    }

    @Test
    void getUnitReturnsDetail() throws Exception {
        UUID unitId = UUID.randomUUID();
        MeasurementUnitDetail detail = MeasurementUnitDetail.builder()
                .id(unitId)
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isActive(true)
                .isBaseUnit(true)
                .build();
        when(unitService.findUnitById(unitId)).thenReturn(detail);

        mockMvc.perform(get(BASE_PATH + "/{id}", unitId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(unitId.toString()))
                .andExpect(jsonPath("$.data.name").value("Kilogramo"))
                .andExpect(jsonPath("$.data.type").value("MASS"));
    }
}
