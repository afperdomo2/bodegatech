package com.afperdomo.bodegatech.common.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Respuesta paginada de la API.
 * Envuelve datos paginados con metadatos de paginación optimizados.
 * Elimina metadatos innecesarios de Spring Page para reducir el tamaño de la respuesta.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PagedResponse<T> {

    private List<T> items;
    private long totalElements;
    private int totalPages;
    private int currentPage;
    private int pageSize;
    private boolean isLast;

    public List<T> getItems() {
        return items;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getPageSize() {
        return pageSize;
    }

    @JsonProperty("isLast")
    public boolean isLast() {
        return isLast;
    }

    /**
     * Constructor a partir de un Page de Spring.
     * Expone {@code currentPage} en base 1 (igual que el parámetro {@code page} de la API).
     *
     * @param page Page de Spring con datos paginados
     */
    public PagedResponse(Page<T> page) {
        this.items = page.getContent();
        this.totalElements = page.getTotalElements();
        this.totalPages = page.getTotalPages();
        this.currentPage = page.getNumber() + 1;
        this.pageSize = page.getSize();
        this.isLast = page.isLast();
    }
}
