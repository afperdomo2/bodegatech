package com.afperdomo.bodegatech.common.specification;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void rejectsTermLongerThanLimit() {
        String term = "a".repeat(TextSearch.MAX_SEARCH_LENGTH + 1);

        assertThatThrownBy(() -> TextSearch.pattern(term))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("no puede superar los 200 caracteres");
    }
}
