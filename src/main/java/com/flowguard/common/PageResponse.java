package com.flowguard.common;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Our own page format, so that the JSON does not change when Spring changes its Page class. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> toDto) {
        return new PageResponse<>(
                page.getContent().stream().map(toDto).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
