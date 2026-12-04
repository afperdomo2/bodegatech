package com.afperdomo.bodegatech.module.report;

import com.afperdomo.bodegatech.module.report.controller.ReportController;
import com.afperdomo.bodegatech.module.report.dto.response.ReportKpisDto;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSeriesPointDto;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSummaryDto;
import com.afperdomo.bodegatech.module.report.dto.response.TopProductDto;
import com.afperdomo.bodegatech.module.report.dto.response.TrendDirection;
import com.afperdomo.bodegatech.module.report.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link ReportController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = ReportController.class, properties = "app.api-key=test-api-key")
class ReportApiContractTest {

    private static final String SUMMARY_PATH = "/api/reports/summary";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportService reportService;

    @Test
    void getSummaryReturnsEnvelopeWithKpisSeriesAndRanking() throws Exception {
        when(reportService.getSummary(30)).thenReturn(summary());

        mockMvc.perform(get(SUMMARY_PATH))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.kpis.exitVolume").value(24592.0))
                .andExpect(jsonPath("$.data.kpis.exitVolumeTrendPct").value(12.5))
                .andExpect(jsonPath("$.data.kpis.turnover").value(4.8))
                .andExpect(jsonPath("$.data.kpis.stockoutIncidents").value(12))
                .andExpect(jsonPath("$.data.series[0].periodStart").value("2026-12-01"))
                .andExpect(jsonPath("$.data.series[0].exits").value(5200.0))
                .andExpect(jsonPath("$.data.topProducts[0].sku").value("PS-400-001"))
                .andExpect(jsonPath("$.data.topProducts[0].name").value("Panel Solar 400W"))
                .andExpect(jsonPath("$.data.topProducts[0].trend").value("UP"));
    }

    @Test
    void getSummaryRejectsDaysOutsideTheSupportedRange() throws Exception {
        mockMvc.perform(get(SUMMARY_PATH).param("days", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/validation-error"))
                .andExpect(jsonPath("$.errors.days").exists());
        mockMvc.perform(get(SUMMARY_PATH).param("days", "9999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.days").exists());
    }

    @Test
    void getSummaryReturnsProblemDetailWhenTheServiceFails() throws Exception {
        when(reportService.getSummary(30)).thenThrow(new IllegalStateException("boom"));

        mockMvc.perform(get(SUMMARY_PATH))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/internal-error"));
    }

    private ReportSummaryDto summary() {
        return ReportSummaryDto.builder()
                .kpis(ReportKpisDto.builder()
                        .exitVolume(new BigDecimal("24592.0000"))
                        .exitVolumeTrendPct(12.5)
                        .turnover(new BigDecimal("4.80"))
                        .stockoutIncidents(12)
                        .stockoutIncidentsTrendPct(-14.3)
                        .build())
                .series(List.of(ReportSeriesPointDto.builder()
                        .periodStart(LocalDate.of(2026, 12, 1))
                        .entries(new BigDecimal("4200.0000"))
                        .exits(new BigDecimal("5200.0000"))
                        .build()))
                .topProducts(List.of(TopProductDto.builder()
                        .sku("PS-400-001")
                        .name("Panel Solar 400W")
                        .units(new BigDecimal("1250.0000"))
                        .trend(TrendDirection.UP)
                        .build()))
                .build();
    }
}
