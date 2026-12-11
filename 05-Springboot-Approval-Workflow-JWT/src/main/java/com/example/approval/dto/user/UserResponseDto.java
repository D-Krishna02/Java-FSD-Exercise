package com.example.approval.dto.user;

import com.example.approval.model.enums.Role;

/** Safe user view - passwordHash is intentionally NOT included. */
public record UserResponseDto(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        int activeRequestCount) {
}
