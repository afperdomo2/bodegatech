package com.afperdomo.bodegatech.module.dashboard;

import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DailyMovementDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardSummaryDto;
import com.afperdomo.bodegatech.module.dashboard.repository.DashboardRepository;
import com.afperdomo.bodegatech.module.dashboard.service.DashboardService;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.support.SecurityTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link DashboardService}.
 * Cubre la composición del resumen: relleno de días, variación y actividad.
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private DashboardRepository dashboardRepository;

    @Spy
    private CurrentUserAuthorities currentUserAuthorities = new CurrentUserAuthorities();

    @InjectMocks
    private DashboardService dashboardService;

    private DashboardRepository.InventoryAggregates inventoryAggregates;
    private DashboardRepository.WarehouseAggregates warehouseAggregates;

    @BeforeEach
    void setUp() {
        SecurityTestSupport.authenticate(UserRole.ADMIN);
        inventoryAggregates = mock(DashboardRepository.InventoryAggregates.class);
        warehouseAggregates = mock(DashboardRepository.WarehouseAggregates.class);
        when(dashboardRepository.findInventoryAggregates()).thenReturn(inventoryAggregates);
        when(dashboardRepository.countWarehouses()).thenReturn(warehouseAggregates);
        when(inventoryAggregates.getInventoryValue()).thenReturn(new BigDecimal("1245000.00"));
        when(inventoryAggregates.getLowStockCount()).thenReturn(14L);
        when(inventoryAggregates.getCriticalStockCount()).thenReturn(2L);
        when(warehouseAggregates.getActiveWarehouses()).thenReturn(3L);
        when(warehouseAggregates.getInactiveWarehouses()).thenReturn(2L);
    }

    @Test
    void getSummaryMapsInventoryAndWarehouseAggregates() {
        stubMovements(0, 0);
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentMovements(anyInt())).thenReturn(List.of());

        DashboardSummaryDto summary = dashboardService.getSummary(7);

        assertThat(summary.getKpis().getInventoryValue()).isEqualByComparingTo("1245000.00");
        assertThat(summary.getKpis().getLowStockCount()).isEqualTo(14);
        assertThat(summary.getKpis().getCriticalStockCount()).isEqualTo(2);
        assertThat(summary.getKpis().getActiveWarehouses()).isEqualTo(3);
        assertThat(summary.getKpis().getInactiveWarehouses()).isEqualTo(2);
    }

    @AfterEach
    void tearDown() {
        SecurityTestSupport.clear();
    }

    @Test
    void getSummaryHidesInventoryValueForOperador() {
        stubMovements(0, 0);
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentMovements(anyInt())).thenReturn(List.of());

        SecurityTestSupport.authenticate(UserRole.OPERADOR);
        DashboardSummaryDto summary = dashboardService.getSummary(7);

        assertThat(summary.getKpis().getInventoryValue()).isNull();
        assertThat(summary.getKpis().getLowStockCount()).isEqualTo(14);
    }

    @Test
    void getSummaryReturnsOnePointPerDayFillingGapsWithZero() {
        LocalDate today = LocalDate.now();
        DashboardRepository.DailyMovement reported = daily(today.minusDays(1),
                "30.0000", "10.0000");
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of(reported));
        stubMovements(0, 0);
        when(dashboardRepository.findRecentMovements(anyInt())).thenReturn(List.of());

        List<DailyMovementDto> series = dashboardService.getSummary(3).getMovementSeries();

        assertThat(series).hasSize(3);
        assertThat(series).extracting(DailyMovementDto::getDate)
                .containsExactly(today.minusDays(2), today.minusDays(1), today);
        assertThat(series.get(1).getEntries()).isEqualByComparingTo("30.0000");
        assertThat(series.get(1).getExits()).isEqualByComparingTo("10.0000");
        assertThat(series.get(0).getEntries()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(series.get(2).getExits()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getSummaryQueriesSeriesFromTheFirstDayAndSplitsMovementTypes() {
        stubMovements(0, 0);
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentMovements(anyInt())).thenReturn(List.of());

        dashboardService.getSummary(7);

        ArgumentCaptor<LocalDateTime> fromCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<List<String>> typesCaptor = ArgumentCaptor.forClass(List.class);
        verify(dashboardRepository).findDailyMovements(fromCaptor.capture(), typesCaptor.capture());

        assertThat(fromCaptor.getValue()).isEqualTo(LocalDate.now().minusDays(6).atStartOfDay());
        assertThat(typesCaptor.getValue()).containsExactlyInAnyOrder(
                MovementType.PURCHASE_ENTRY.name(),
                MovementType.TRANSFER_ENTRY.name(),
                MovementType.ADJUSTMENT_POS.name());
    }

    @Test
    void getSummaryMapsRecentMovements() {
        UUID movementId = UUID.randomUUID();
        DashboardRepository.RecentMovement recent = mock(DashboardRepository.RecentMovement.class);
        when(recent.getId()).thenReturn(movementId);
        when(recent.getType()).thenReturn(MovementType.PURCHASE_ENTRY.name());
        when(recent.getWarehouseName()).thenReturn("Bodega Central");
        when(recent.getUnits()).thenReturn(new BigDecimal("50.0000"));
        when(recent.getItemCount()).thenReturn(1L);
        when(recent.getOccurredAt()).thenReturn(LocalDateTime.of(2026, 12, 1, 9, 30));

        stubMovements(0, 0);
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentMovements(5)).thenReturn(List.of(recent));

        DashboardSummaryDto summary = dashboardService.getSummary(7);

        assertThat(summary.getRecentMovements()).singleElement().satisfies(dto -> {
            assertThat(dto.getId()).isEqualTo(movementId);
            assertThat(dto.getType()).isEqualTo(MovementType.PURCHASE_ENTRY);
            assertThat(dto.getWarehouseName()).isEqualTo("Bodega Central");
            assertThat(dto.getUnits()).isEqualByComparingTo("50.0000");
            assertThat(dto.getItemCount()).isEqualTo(1);
            assertThat(dto.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 30));
        });
        verify(dashboardRepository).findRecentMovements(5);
    }

    @Test
    void trendIsZeroWhenThereWereNoMovementsTodayOrYesterday() {
        stubMovements(0, 0);
        stubEmptySeriesAndActivity();

        assertThat(dashboardService.getSummary(7).getKpis().getMovementsTrendPct()).isZero();
    }

    @Test
    void trendIsHundredPercentWhenYesterdayHadNoMovements() {
        stubMovements(4, 0);
        stubEmptySeriesAndActivity();

        DashboardSummaryDto summary = dashboardService.getSummary(7);

        assertThat(summary.getKpis().getMovementsToday()).isEqualTo(4);
        assertThat(summary.getKpis().getMovementsTrendPct()).isEqualTo(100.0);
    }

    @Test
    void trendRoundsTheVariationToOneDecimal() {
        stubMovements(5, 8);
        stubEmptySeriesAndActivity();

        assertThat(dashboardService.getSummary(7).getKpis().getMovementsTrendPct()).isEqualTo(-37.5);
    }

    @Test
    void missingCountsFallBackToZero() {
        when(inventoryAggregates.getLowStockCount()).thenReturn(null);
        when(inventoryAggregates.getCriticalStockCount()).thenReturn(null);
        when(warehouseAggregates.getActiveWarehouses()).thenReturn(null);
        when(warehouseAggregates.getInactiveWarehouses()).thenReturn(null);
        stubMovements(0, 0);
        stubEmptySeriesAndActivity();

        DashboardSummaryDto summary = dashboardService.getSummary(7);

        assertThat(summary.getKpis().getLowStockCount()).isZero();
        assertThat(summary.getKpis().getCriticalStockCount()).isZero();
        assertThat(summary.getKpis().getActiveWarehouses()).isZero();
        assertThat(summary.getKpis().getInactiveWarehouses()).isZero();
    }

    private void stubMovements(long today, long yesterday) {
        when(dashboardRepository.countMovementsBetween(any(), any()))
                .thenReturn(today)
                .thenReturn(yesterday);
    }

    private void stubEmptySeriesAndActivity() {
        when(dashboardRepository.findDailyMovements(any(), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentMovements(anyInt())).thenReturn(List.of());
    }

    private DashboardRepository.DailyMovement daily(LocalDate day, String entries, String exits) {
        DashboardRepository.DailyMovement row = mock(DashboardRepository.DailyMovement.class);
        when(row.getDay()).thenReturn(day);
        when(row.getEntries()).thenReturn(new BigDecimal(entries));
        when(row.getExits()).thenReturn(new BigDecimal(exits));
        return row;
    }
}
