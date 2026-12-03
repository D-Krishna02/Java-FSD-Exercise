package com.training.user_registration.dto;

public record UserResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber
) {
}
