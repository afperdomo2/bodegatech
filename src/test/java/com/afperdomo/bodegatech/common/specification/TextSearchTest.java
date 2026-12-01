package com.afperdomo.bodegatech.common.specification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextSearchTest {

    @Test
    void returnsNullWhenSearchIsNull() {
        assertThat(TextSearch.pattern(null)).isNull();
    }

    @Test
    void returnsNullWhenSearchIsBlank() {
        assertThat(TextSearch.pattern("   ")).isNull();
    }

    @Test
    void trimsAndLowercasesTheTerm() {
        assertThat(TextSearch.pattern("  LapTop Dell  ")).isEqualTo("%laptop dell%");
    }
}
