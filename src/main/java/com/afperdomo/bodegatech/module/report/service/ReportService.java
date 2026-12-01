package com.afperdomo.bodegatech.module.report.service;

import com.afperdomo.bodegatech.common.util.TrendCalculator;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.report.dto.response.ReportKpisDto;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSeriesPointDto;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSummaryDto;
import com.afperdomo.bodegatech.module.report.dto.response.TopProductDto;
import com.afperdomo.bodegatech.module.report.dto.response.TrendDirection;
import com.afperdomo.bodegatech.module.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Calcula el reporte operativo de un periodo y lo compara con el periodo
 * anterior de la misma duración.
 *
 * <p>Definiciones acordadas (ADR-0014):
 * <ul>
 *   <li>Volumen de salidas: unidades de movimientos que restan stock.</li>
 *   <li>Rotación del periodo: salidas del periodo ÷ stock total actual. Es una
 *       aproximación porque el sistema no guarda snapshots históricos de stock.</li>
 *   <li>Rupturas: productos distintos que quedaron con {@code currentStock <= 0}
 *       en alguna línea de movimiento del periodo.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    static final int TOP_PRODUCTS_LIMIT = 5;
    static final double TREND_THRESHOLD_PCT = 10.0;
    private static final int DAYS_FOR_DAILY_SERIES = 7;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final ReportRepository reportRepository;

    /**
     * Construye el reporte de los últimos {@code days} días.
     *
     * <p>Ejecuta cinco consultas de solo lectura (volumen, rupturas, stock
     * total, serie y ranking) y rellena con ceros los periodos sin movimientos
     * para que el gráfico no tenga huecos.
     *
     * @param days tamaño del periodo en días (el controlador lo acota a 1–365)
     * @return reporte listo para el cliente; nunca {@code null}
     */
    public ReportSummaryDto getSummary(int days) {
        LocalDate firstDay = LocalDate.now().minusDays(days - 1L);
        LocalDate endExclusive = LocalDate.now().plusDays(1);
        LocalDate previousFirstDay = firstDay.minusDays(days);
        log.info("Obteniendo reporte. days={}, desde={}, hasta={}", days, firstDay, endExclusive);

        List<String> entryTypes = movementTypes(true);
        List<String> exitTypes = movementTypes(false);

        ReportRepository.PeriodComparison volume = reportRepository.findExitVolume(
                firstDay.atStartOfDay(), previousFirstDay.atStartOfDay(),
                endExclusive.atStartOfDay(), exitTypes);
        ReportRepository.CountComparison incidents = reportRepository.findStockoutIncidents(
                firstDay.atStartOfDay(), previousFirstDay.atStartOfDay(), endExclusive.atStartOfDay());

        BigDecimal exitVolume = volume.getCurrent() == null ? ZERO : volume.getCurrent();
        long incidentsCurrent = valueOf(incidents.getCurrent());
        long incidentsPrevious = valueOf(incidents.getPrevious());

        return ReportSummaryDto.builder()
                .kpis(ReportKpisDto.builder()
                        .exitVolume(exitVolume)
                        .exitVolumeTrendPct(TrendCalculator.percentage(volume.getCurrent(), volume.getPrevious()))
                        .turnover(rotation(exitVolume, reportRepository.findTotalStock()))
                        .stockoutIncidents(incidentsCurrent)
                        .stockoutIncidentsTrendPct(TrendCalculator.percentage(incidentsCurrent, incidentsPrevious))
                        .build())
                .series(buildSeries(days, firstDay, endExclusive, entryTypes, exitTypes))
                .topProducts(buildTopProducts(firstDay, previousFirstDay, endExclusive, exitTypes))
                .build();
    }

    private List<ReportSeriesPointDto> buildSeries(int days, LocalDate firstDay, LocalDate endExclusive,
                                                   List<String> entryTypes, List<String> exitTypes) {
        String bucket = days <= DAYS_FOR_DAILY_SERIES ? "day" : "week";

        Map<LocalDate, ReportRepository.SeriesPoint> byPeriod = reportRepository.findSeries(
                        firstDay.atStartOfDay(), endExclusive.atStartOfDay(), bucket, entryTypes, exitTypes)
                .stream()
                .collect(Collectors.toMap(ReportRepository.SeriesPoint::getPeriodStart,
                        point -> point, (first, second) -> first));

        return periods(bucket, firstDay, endExclusive).stream()
                .map(period -> {
                    ReportRepository.SeriesPoint point = byPeriod.get(period);
                    return ReportSeriesPointDto.builder()
                            .periodStart(period)
                            .entries(point == null ? ZERO : point.getEntries())
                            .exits(point == null ? ZERO : point.getExits())
                            .build();
                })
                .toList();
    }

    private List<TopProductDto> buildTopProducts(LocalDate firstDay, LocalDate previousFirstDay,
                                                 LocalDate endExclusive, List<String> exitTypes) {
        return reportRepository.findTopProducts(
                        firstDay.atStartOfDay(), previousFirstDay.atStartOfDay(),
                        endExclusive.atStartOfDay(), exitTypes, TOP_PRODUCTS_LIMIT)
                .stream()
                .map(row -> TopProductDto.builder()
                        .sku(row.getSku())
                        .name(row.getName())
                        .units(row.getUnits())
                        .trend(trend(row.getUnits(), row.getPreviousUnits()))
                        .build())
                .toList();
    }

    /**
     * Periodos que deben aparecer en la serie, aunque no tengan movimientos.
     * Para semanas se alinea al lunes, igual que {@code date_trunc('week')}.
     */
    private List<LocalDate> periods(String bucket, LocalDate firstDay, LocalDate endExclusive) {
        if ("day".equals(bucket)) {
            return firstDay.datesUntil(endExclusive).toList();
        }

        LocalDate firstWeek = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return firstWeek.datesUntil(endExclusive, Period.ofWeeks(1)).toList();
    }

    /**
     * Rotación del periodo: salidas ÷ stock total actual.
     * Sin stock, la rotación es 0 para no dividir por cero.
     */
    private BigDecimal rotation(BigDecimal exitVolume, BigDecimal totalStock) {
        if (totalStock == null || totalStock.compareTo(ZERO) <= 0) {
            return ZERO;
        }
        return exitVolume.divide(totalStock, 2, RoundingMode.HALF_UP);
    }

    private TrendDirection trend(BigDecimal current, BigDecimal previous) {
        double currentValue = current == null ? 0.0 : current.doubleValue();
        double previousValue = previous == null ? 0.0 : previous.doubleValue();

        if (previousValue == 0.0) {
            return currentValue > 0.0 ? TrendDirection.UP : TrendDirection.FLAT;
        }

        double change = (currentValue - previousValue) * 100.0 / previousValue;
        if (change >= TREND_THRESHOLD_PCT) {
            return TrendDirection.UP;
        }
        if (change <= -TREND_THRESHOLD_PCT) {
            return TrendDirection.DOWN;
        }
        return TrendDirection.FLAT;
    }

    private List<String> movementTypes(boolean increasing) {
        return Arrays.stream(MovementType.values())
                .filter(type -> type.isStockIncrease() == increasing)
                .map(Enum::name)
                .toList();
    }

    private long valueOf(Long value) {
        return value == null ? 0L : value;
    }
}
