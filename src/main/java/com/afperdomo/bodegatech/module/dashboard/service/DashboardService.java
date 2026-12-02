package com.afperdomo.bodegatech.module.dashboard.service;

import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import com.afperdomo.bodegatech.common.util.TrendCalculator;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DailyMovementDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardKpisDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardSummaryDto;
import com.afperdomo.bodegatech.module.dashboard.dto.response.RecentMovementDto;
import com.afperdomo.bodegatech.module.dashboard.repository.DashboardRepository;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Calcula el resumen agregado del dashboard.
 *
 * <p>Delega todas las agregaciones en {@link DashboardRepository} y solo compone
 * la respuesta: rellena con ceros los días sin movimientos, calcula la variación
 * frente a ayer y traduce los tipos de movimiento.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    static final int RECENT_MOVEMENTS_LIMIT = 5;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final DashboardRepository dashboardRepository;
    private final CurrentUserAuthorities currentUserAuthorities;

    /**
     * Construye el resumen del dashboard para los últimos {@code days} días.
     *
     * <p>Ejecuta seis consultas de solo lectura: agregados de inventario,
     * conteo de bodegas, serie diaria, movimientos de hoy, movimientos de ayer
     * y actividad reciente. La serie siempre devuelve un punto por día, con
     * ceros incluidos, para que el gráfico no tenga huecos.
     *
     * @param days cantidad de días de la serie (el controlador la acota a 1–90)
     * @return resumen listo para el cliente; nunca {@code null}
     */
    public DashboardSummaryDto getSummary(int days) {
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(days - 1L);
        log.info("Obteniendo resumen del dashboard. days={}", days);

        DashboardRepository.InventoryAggregates inventory = dashboardRepository.findInventoryAggregates();
        DashboardRepository.WarehouseAggregates warehouses = dashboardRepository.countWarehouses();
        long movementsToday = dashboardRepository.countMovementsBetween(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        long movementsYesterday = dashboardRepository.countMovementsBetween(
                today.minusDays(1).atStartOfDay(), today.atStartOfDay());

        BigDecimal inventoryValue = inventory.getInventoryValue();
        boolean canViewCosts = currentUserAuthorities.hasAnyRole("ADMIN", "SUPERVISOR", "CONSULTOR");

        return DashboardSummaryDto.builder()
                .kpis(DashboardKpisDto.builder()
                        .inventoryValue(canViewCosts ? inventoryValue : null)
                        .lowStockCount(valueOf(inventory.getLowStockCount()))
                        .criticalStockCount(valueOf(inventory.getCriticalStockCount()))
                        .activeWarehouses(valueOf(warehouses.getActiveWarehouses()))
                        .inactiveWarehouses(valueOf(warehouses.getInactiveWarehouses()))
                        .movementsToday(movementsToday)
                        .movementsTrendPct(trendPercentage(movementsToday, movementsYesterday))
                        .build())
                .movementSeries(buildSeries(firstDay, today))
                .recentMovements(buildRecentMovements())
                .build();
    }

    private List<DailyMovementDto> buildSeries(LocalDate firstDay, LocalDate today) {
        List<String> entryTypes = Arrays.stream(MovementType.values())
                .filter(MovementType::isStockIncrease)
                .map(Enum::name)
                .toList();

        Map<LocalDate, DashboardRepository.DailyMovement> byDay = dashboardRepository
                .findDailyMovements(firstDay.atStartOfDay(), entryTypes)
                .stream()
                .collect(Collectors.toMap(DashboardRepository.DailyMovement::getDay,
                        Function.identity(), (first, second) -> first));

        return firstDay.datesUntil(today.plusDays(1))
                .map(day -> {
                    DashboardRepository.DailyMovement row = byDay.get(day);
                    return DailyMovementDto.builder()
                            .date(day)
                            .entries(row == null ? ZERO : row.getEntries())
                            .exits(row == null ? ZERO : row.getExits())
                            .build();
                })
                .toList();
    }

    private List<RecentMovementDto> buildRecentMovements() {
        return dashboardRepository.findRecentMovements(RECENT_MOVEMENTS_LIMIT).stream()
                .map(row -> RecentMovementDto.builder()
                        .id(row.getId())
                        .type(MovementType.valueOf(row.getType()))
                        .warehouseName(row.getWarehouseName())
                        .units(row.getUnits())
                        .itemCount(valueOf(row.getItemCount()))
                        .occurredAt(row.getOccurredAt())
                        .build())
                .toList();
    }

    /**
     * Variación porcentual de hoy frente a ayer.
     * Sin movimientos ayer, un día con actividad vale 100 % y un día sin
     * actividad vale 0 %, evitando divisiones por cero.
     */
    private double trendPercentage(long today, long yesterday) {
        return TrendCalculator.percentage(today, yesterday);
    }

    private long valueOf(Long value) {
        return value == null ? 0L : value;
    }
}
