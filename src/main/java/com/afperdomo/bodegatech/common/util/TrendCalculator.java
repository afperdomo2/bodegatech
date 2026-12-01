package com.afperdomo.bodegatech.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Variaciones porcentuales entre dos periodos para KPIs y reportes.
 *
 * <p>Centraliza la regla de negocio para que dashboard y reportes no la
 * dupliquen: sin base previa, un periodo con actividad vale 100 % y uno sin
 * actividad vale 0 %, evitando divisiones por cero.
 */
public final class TrendCalculator {

    private TrendCalculator() {
    }

    /**
     * Calcula la variación porcentual de dos conteos.
     *
     * @param current  valor del periodo actual
     * @param previous valor del periodo anterior
     * @return porcentaje redondeado a un decimal; 0 si ambos son 0
     */
    public static double percentage(long current, long previous) {
        if (previous == 0) {
            return current == 0 ? 0.0 : 100.0;
        }
        return round((current - previous) * 100.0 / previous);
    }

    /**
     * Calcula la variación porcentual de dos importes o cantidades.
     *
     * @param current  valor del periodo actual
     * @param previous valor del periodo anterior
     * @return porcentaje redondeado a un decimal; 0 si ambos son 0
     */
    public static double percentage(BigDecimal current, BigDecimal previous) {
        double currentValue = current == null ? 0.0 : current.doubleValue();
        double previousValue = previous == null ? 0.0 : previous.doubleValue();

        if (previousValue == 0.0) {
            return currentValue == 0.0 ? 0.0 : 100.0;
        }
        return round((currentValue - previousValue) * 100.0 / previousValue);
    }

    private static double round(double percentage) {
        return BigDecimal.valueOf(percentage)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
