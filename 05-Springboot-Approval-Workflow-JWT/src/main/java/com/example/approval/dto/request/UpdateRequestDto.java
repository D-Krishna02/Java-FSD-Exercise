package com.example.approval.dto.request;

import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of PUT /api/requests/{id}. Only DRAFT requests can be updated. */
public record UpdateRequestDto(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull RequestCategory category,
        @NotNull RequestPriority priority) {
}
