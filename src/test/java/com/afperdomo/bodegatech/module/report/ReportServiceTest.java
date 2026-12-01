package com.afperdomo.bodegatech.module.report;

import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSeriesPointDto;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSummaryDto;
import com.afperdomo.bodegatech.module.report.dto.response.TopProductDto;
import com.afperdomo.bodegatech.module.report.dto.response.TrendDirection;
import com.afperdomo.bodegatech.module.report.repository.ReportRepository;
import com.afperdomo.bodegatech.module.report.service.ReportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link ReportService}.
 * Cubre indicadores, series con huecos, rotación y tendencias del ranking.
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ReportRepository reportRepository;

    @InjectMocks
    private ReportService reportService;

    private ReportRepository.SeriesPoint seriesPoint;
    private ReportRepository.TopProductRow topProduct;

    @BeforeEach
    void setUp() {
        seriesPoint = mock(ReportRepository.SeriesPoint.class);
        topProduct = mock(ReportRepository.TopProductRow.class);

        ReportRepository.PeriodComparison volume = period("100.0000", "80.0000");
        ReportRepository.CountComparison incidents = count(4L, 5L);
        when(reportRepository.findExitVolume(any(), any(), any(), any())).thenReturn(volume);
        when(reportRepository.findStockoutIncidents(any(), any(), any())).thenReturn(incidents);
        when(reportRepository.findTotalStock()).thenReturn(new BigDecimal("500.0000"));
        when(reportRepository.findSeries(any(), any(), any(), any(), any())).thenReturn(List.of());
        when(reportRepository.findTopProducts(any(), any(), any(), any(), anyInt())).thenReturn(List.of());
    }

    @Test
    void getSummaryComputesKpisAndRotation() {
        ReportSummaryDto summary = reportService.getSummary(30);

        assertThat(summary.getKpis().getExitVolume()).isEqualByComparingTo("100.0000");
        assertThat(summary.getKpis().getExitVolumeTrendPct()).isEqualTo(25.0);
        assertThat(summary.getKpis().getTurnover()).isEqualByComparingTo("0.20");
        assertThat(summary.getKpis().getStockoutIncidents()).isEqualTo(4);
        assertThat(summary.getKpis().getStockoutIncidentsTrendPct()).isEqualTo(-20.0);
    }

    @Test
    void rotationIsZeroWhenThereIsNoStock() {
        when(reportRepository.findTotalStock()).thenReturn(BigDecimal.ZERO);

        assertThat(reportService.getSummary(30).getKpis().getTurnover())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void getSummaryReturnsOnePointPerDayForShortRanges() {
        LocalDate today = LocalDate.now();
        when(seriesPoint.getPeriodStart()).thenReturn(today.minusDays(1));
        when(seriesPoint.getEntries()).thenReturn(new BigDecimal("30.0000"));
        when(seriesPoint.getExits()).thenReturn(new BigDecimal("10.0000"));
        when(reportRepository.findSeries(any(), any(), any(), any(), any())).thenReturn(List.of(seriesPoint));

        List<ReportSeriesPointDto> series = reportService.getSummary(7).getSeries();

        assertThat(series).hasSize(7);
        assertThat(series).extracting(ReportSeriesPointDto::getPeriodStart)
                .containsExactly(today.minusDays(6), today.minusDays(5), today.minusDays(4), today.minusDays(3),
                        today.minusDays(2), today.minusDays(1), today);
        assertThat(series.get(5).getEntries()).isEqualByComparingTo("30.0000");
        assertThat(series.get(0).getExits()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(reportRepository).findSeries(any(), any(), eq("day"), any(), any());
    }

    @Test
    void getSummaryAlignsLongRangesToWeeks() {
        LocalDate firstDay = LocalDate.now().minusDays(29);

        List<ReportSeriesPointDto> series = reportService.getSummary(30).getSeries();

        verify(reportRepository).findSeries(any(), any(), eq("week"), any(), any());
        assertThat(series).isNotEmpty();
        assertThat(series.get(0).getPeriodStart().getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(series.get(0).getPeriodStart()).isBeforeOrEqualTo(firstDay);
        assertThat(series.get(0).getPeriodStart().plusWeeks(1)).isAfter(firstDay);
    }

    @Test
    void getSummaryQueriesMovementTypesByDirection() {
        reportService.getSummary(30);

        ArgumentCaptor<List<String>> entryCaptor = listCaptor();
        ArgumentCaptor<List<String>> exitCaptor = listCaptor();
        verify(reportRepository).findSeries(any(), any(), any(), entryCaptor.capture(), exitCaptor.capture());

        assertThat(entryCaptor.getValue()).containsExactlyInAnyOrder(
                MovementType.PURCHASE_ENTRY.name(),
                MovementType.TRANSFER_ENTRY.name(),
                MovementType.ADJUSTMENT_POS.name());
        assertThat(exitCaptor.getValue()).containsExactlyInAnyOrder(
                MovementType.SALE_EXIT.name(),
                MovementType.TRANSFER_EXIT.name(),
                MovementType.ADJUSTMENT_NEG.name());
    }

    @Test
    void rankingLimitsToFiveProductsAndMapsTheTopRow() {
        when(topProduct.getSku()).thenReturn("SKU-UP");
        when(topProduct.getName()).thenReturn("Sube");
        when(topProduct.getUnits()).thenReturn(new BigDecimal("120.0000"));
        when(topProduct.getPreviousUnits()).thenReturn(new BigDecimal("100.0000"));
        when(reportRepository.findTopProducts(any(), any(), any(), any(), anyInt()))
                .thenReturn(List.of(topProduct));

        List<TopProductDto> products = reportService.getSummary(30).getTopProducts();

        assertThat(products).singleElement().satisfies(product -> {
            assertThat(product.getSku()).isEqualTo("SKU-UP");
            assertThat(product.getName()).isEqualTo("Sube");
            assertThat(product.getUnits()).isEqualByComparingTo("120.0000");
            assertThat(product.getTrend()).isEqualTo(TrendDirection.UP);
        });
        verify(reportRepository).findTopProducts(any(), any(), any(), any(), eq(5));
    }

    @Test
    void rankingMarksDownWhenVolumeFallsTenPercentOrMore() {
        when(topProduct.getSku()).thenReturn("SKU-DOWN");
        when(topProduct.getName()).thenReturn("Baja");
        when(topProduct.getUnits()).thenReturn(new BigDecimal("50.0000"));
        when(topProduct.getPreviousUnits()).thenReturn(new BigDecimal("100.0000"));
        when(reportRepository.findTopProducts(any(), any(), any(), any(), anyInt()))
                .thenReturn(List.of(topProduct));

        assertThat(reportService.getSummary(30).getTopProducts()).singleElement()
                .extracting(TopProductDto::getTrend).isEqualTo(TrendDirection.DOWN);
    }

    @Test
    void rankingMarksFlatWithinTheThreshold() {
        when(topProduct.getSku()).thenReturn("SKU-FLAT");
        when(topProduct.getName()).thenReturn("Igual");
        when(topProduct.getUnits()).thenReturn(new BigDecimal("100.0000"));
        when(topProduct.getPreviousUnits()).thenReturn(new BigDecimal("95.0000"));
        when(reportRepository.findTopProducts(any(), any(), any(), any(), anyInt()))
                .thenReturn(List.of(topProduct));

        assertThat(reportService.getSummary(30).getTopProducts()).singleElement()
                .extracting(TopProductDto::getTrend).isEqualTo(TrendDirection.FLAT);
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<String>> listCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }

    private ReportRepository.PeriodComparison period(String current, String previous) {
        ReportRepository.PeriodComparison comparison = mock(ReportRepository.PeriodComparison.class);
        when(comparison.getCurrent()).thenReturn(new BigDecimal(current));
        when(comparison.getPrevious()).thenReturn(new BigDecimal(previous));
        return comparison;
    }

    private ReportRepository.CountComparison count(long current, long previous) {
        ReportRepository.CountComparison comparison = mock(ReportRepository.CountComparison.class);
        when(comparison.getCurrent()).thenReturn(current);
        when(comparison.getPrevious()).thenReturn(previous);
        return comparison;
    }
}
