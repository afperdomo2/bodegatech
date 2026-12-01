package com.afperdomo.bodegatech.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link TrendCalculator}.
 */
class TrendCalculatorTest {

    @Test
    void countTrendComputesPercentageRoundedToOneDecimal() {
        assertThat(TrendCalculator.percentage(27, 25)).isEqualTo(8.0);
        assertThat(TrendCalculator.percentage(5, 8)).isEqualTo(-37.5);
        assertThat(TrendCalculator.percentage(2, 3)).isEqualTo(-33.3);
    }

    @Test
    void countTrendHandlesZeroBaseWithoutDividingByZero() {
        assertThat(TrendCalculator.percentage(0, 0)).isZero();
        assertThat(TrendCalculator.percentage(4, 0)).isEqualTo(100.0);
    }

    @Test
    void amountTrendComparesBigDecimals() {
        assertThat(TrendCalculator.percentage(new BigDecimal("30"), new BigDecimal("20"))).isEqualTo(50.0);
        assertThat(TrendCalculator.percentage(new BigDecimal("10"), new BigDecimal("40"))).isEqualTo(-75.0);
    }

    @Test
    void amountTrendTreatsNullsAsZero() {
        assertThat(TrendCalculator.percentage(null, null)).isZero();
        assertThat(TrendCalculator.percentage(new BigDecimal("5"), null)).isEqualTo(100.0);
        assertThat(TrendCalculator.percentage(null, new BigDecimal("5"))).isEqualTo(-100.0);
    }
}
