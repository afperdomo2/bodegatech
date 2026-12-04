package com.afperdomo.bodegatech.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.data.domain.Sort;

/**
 * Convierte el parámetro {@code direction} sin distinguir mayúsculas.
 * Valores distintos de {@code asc}/{@code desc} fallan y se traducen a un 400.
 */
public class SortDirectionConverter implements Converter<String, Sort.Direction> {

    @Override
    public Sort.Direction convert(String source) {
        return Sort.Direction.fromString(source.trim());
    }
}
