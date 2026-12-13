package com.training.user_registration.dto;

public record UserResponse(
        String id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber
) {
}
