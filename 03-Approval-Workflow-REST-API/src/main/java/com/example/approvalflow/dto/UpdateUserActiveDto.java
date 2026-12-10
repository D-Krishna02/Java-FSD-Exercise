package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotNull;

/** Body for PATCH /api/users/{id}/active. */
public record UpdateUserActiveDto(
        @NotNull Boolean active
) {
}
