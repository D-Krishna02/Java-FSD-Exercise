package com.example.approval.dto.request;

import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;

/** Filters for GET /api/requests. Every field is optional. */
public record RequestSearchDto(
        RequestStatus status,
        RequestPriority priority,
        RequestCategory category,
        String createdByUserId,
        String assignedReviewerId,
        Integer page,
        Integer size) {
}
