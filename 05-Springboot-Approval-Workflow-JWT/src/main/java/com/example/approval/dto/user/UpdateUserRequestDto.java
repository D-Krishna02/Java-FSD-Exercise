package com.example.approval.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of PUT /api/users/{id}. */
public record UpdateUserRequestDto(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 180) String email) {
}
