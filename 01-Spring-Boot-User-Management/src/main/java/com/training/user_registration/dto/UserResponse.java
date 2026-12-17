package com.training.user_registration.dto;

import com.training.user_registration.model.Status;

public record UserResponse(
        String id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        Status status
) {
}
