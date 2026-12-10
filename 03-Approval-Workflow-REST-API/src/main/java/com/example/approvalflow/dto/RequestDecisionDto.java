package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record RequestDecisionDto(
        @NotBlank String reviewerUserId,
        String reason
) {
}
