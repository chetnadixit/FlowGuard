package com.flowguard.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** The page and size query parameters. The limits stop a caller from asking for everything at once. */
public record PageQuery(
        @Min(0) @Max(100_000) Integer page,
        @Min(1) @Max(100) Integer size) {

    public PageQuery {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }

    public Pageable newestFirst() {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
    }

    public Pageable oldestFirst() {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
    }
}
