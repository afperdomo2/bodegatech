package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitarios de {@link Sorting}, sin contexto de Spring.
 */
class SortingTest {

    private static final Set<String> ALLOWED = Set.of("name", "createdAt");

    @Test
    void allowedFieldKeepsDirectionAndAddsCreatedAtTiebreaker() {
        Sort sort = Sorting.resolve(Sort.Direction.ASC, "name", ALLOWED);

        assertThat(sort).containsExactly(
                Sort.Order.asc("name"),
                Sort.Order.desc("createdAt"));
    }

    @Test
    void createdAtDoesNotDuplicateTheTiebreaker() {
        Sort sort = Sorting.resolve(Sort.Direction.DESC, "createdAt", ALLOWED);

        assertThat(sort).containsExactly(Sort.Order.desc("createdAt"));
    }

    @Test
    void unknownFieldIsRejected() {
        assertThatThrownBy(() -> Sorting.resolve(Sort.Direction.DESC, "bogus", ALLOWED))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("sortBy")
                .hasMessageContaining("createdAt")
                .hasMessageContaining("name");
    }
}
