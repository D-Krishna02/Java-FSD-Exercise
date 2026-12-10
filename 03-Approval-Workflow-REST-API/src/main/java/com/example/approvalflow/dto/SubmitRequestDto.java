package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

/** Body for submitting a DRAFT request: the reviewer to assign it to. */
public record SubmitRequestDto(
        @NotBlank String reviewerUserId
) {
}
