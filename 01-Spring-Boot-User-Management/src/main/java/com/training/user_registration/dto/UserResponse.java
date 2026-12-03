package com.training.userregistration.dto;

public record UserResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber
) {
}

