package com.example.approvalflow.common;

import java.util.List;

/** Simple, stable JSON shape for paginated lists. */
public record PageResponse<T>(
        List<T> content, int page, int size, long totalElements, int totalPages
) {
}
