package com.afperdomo.bodegatech.module.dashboard;

import com.afperdomo.bodegatech.module.dashboard.controller.DashboardController;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DailyMovementDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardKpisDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardSummaryDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.RecentMovementDto;
import com.afperdomo.bodegatech.module.dashboard.service.DashboardService;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link DashboardController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = DashboardController.class, properties = "app.api-key=test-api-key")
class DashboardApiContractTest {

    private static final String SUMMARY_PATH = "/api/dashboard/summary";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DashboardService dashboardService;

    @Test
    void getSummaryReturnsEnvelopeWithKpisSeriesAndActivity() throws Exception {
        when(dashboardService.getSummary(7)).thenReturn(summary());

        mockMvc.perform(get(SUMMARY_PATH))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.kpis.inventoryValue").value(1245000.00))
                .andExpect(jsonPath("$.data.kpis.lowStockCount").value(14))
                .andExpect(jsonPath("$.data.kpis.movementsTrendPct").value(8.0))
                .andExpect(jsonPath("$.data.movementSeries[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.data.movementSeries[0].entries").value(120.0))
                .andExpect(jsonPath("$.data.recentMovements[0].type").value("PURCHASE_ENTRY"))
                .andExpect(jsonPath("$.data.recentMovements[0].warehouseName").value("Bodega Central"));
    }

    @Test
    void getSummaryRejectsDaysOutsideTheSupportedRange() throws Exception {
        mockMvc.perform(get(SUMMARY_PATH).param("days", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/validation-error"))
                .andExpect(jsonPath("$.errors.days").exists());
        mockMvc.perform(get(SUMMARY_PATH).param("days", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.days").exists());
    }

    @Test
    void getSummaryReturnsProblemDetailWhenTheServiceFails() throws Exception {
        when(dashboardService.getSummary(7)).thenThrow(new IllegalStateException("boom"));

        mockMvc.perform(get(SUMMARY_PATH))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/internal-error"))
                .andExpect(jsonPath("$.status").value(500));
    }

    private DashboardSummaryDto summary() {
        return DashboardSummaryDto.builder()
                .kpis(DashboardKpisDto.builder()
                        .inventoryValue(new BigDecimal("1245000.00"))
                        .lowStockCount(14)
                        .criticalStockCount(2)
                        .activeWarehouses(3)
                        .inactiveWarehouses(2)
                        .movementsToday(27)
                        .movementsTrendPct(8.0)
                        .build())
                .movementSeries(List.of(DailyMovementDto.builder()
                        .date(LocalDate.of(2026, 12, 1))
                        .entries(new BigDecimal("120.0000"))
                        .exits(new BigDecimal("85.0000"))
                        .build()))
                .recentMovements(List.of(RecentMovementDto.builder()
                        .id(UUID.randomUUID())
                        .type(MovementType.PURCHASE_ENTRY)
                        .warehouseName("Bodega Central")
                        .units(new BigDecimal("50.0000"))
                        .itemCount(1)
                        .occurredAt(LocalDateTime.of(2026, 12, 1, 9, 30))
                        .build()))
                .build();
    }
}
