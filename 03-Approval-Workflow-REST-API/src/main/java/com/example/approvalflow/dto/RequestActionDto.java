package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

/** Body for close / archive / delete: who performs the action, plus optional remarks. */
public record RequestActionDto(
        @NotBlank String userId,
        String remarks
) {
}
