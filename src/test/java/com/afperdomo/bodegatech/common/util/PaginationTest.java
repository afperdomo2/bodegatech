package com.afperdomo.bodegatech.common.util;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link Pagination}, sin contexto de Spring.
 */
class PaginationTest {

    private static final Sort SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    @Test
    void firstPageMapsToSpringPageZero() {
        Pageable pageable = Pagination.toPageable(1, 10, SORT);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(SORT);
    }

    @Test
    void secondPageMapsToSpringPageOne() {
        assertThat(Pagination.toPageable(2, 25, SORT).getPageNumber()).isEqualTo(1);
    }

    @Test
    void zeroOrNegativePageFallsBackToFirstPage() {
        assertThat(Pagination.toPageable(0, 10, SORT).getPageNumber()).isZero();
        assertThat(Pagination.toPageable(-5, 10, SORT).getPageNumber()).isZero();
    }
}
