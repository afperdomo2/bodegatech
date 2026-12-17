package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void maxPageSizeIsAccepted() {
        assertThat(Pagination.toPageable(1, Pagination.MAX_PAGE_SIZE, SORT).getPageSize())
                .isEqualTo(Pagination.MAX_PAGE_SIZE);
    }

    @Test
    void pageBelowOneIsRejected() {
        assertThatThrownBy(() -> Pagination.toPageable(0, 10, SORT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> Pagination.toPageable(-5, 10, SORT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("page");
    }

    @Test
    void sizeBelowOneIsRejected() {
        assertThatThrownBy(() -> Pagination.toPageable(1, 0, SORT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() -> Pagination.toPageable(1, -2, SORT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("size");
    }

    @Test
    void sizeAboveMaximumIsRejected() {
        assertThatThrownBy(() -> Pagination.toPageable(1, Pagination.MAX_PAGE_SIZE + 1, SORT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("size");
    }
}
