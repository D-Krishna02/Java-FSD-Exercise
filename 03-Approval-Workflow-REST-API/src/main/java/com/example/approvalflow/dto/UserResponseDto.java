package com.example.approvalflow.dto;

import com.example.approvalflow.enums.Role;

public record UserResponseDto(
        String id, String name, String email, Role role,
        boolean active, int activeRequestCount
) {
}
