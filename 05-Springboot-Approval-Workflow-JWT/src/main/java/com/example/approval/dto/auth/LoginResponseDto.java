package com.example.approval.dto.auth;

import com.example.approval.dto.user.UserResponseDto;

/**
 * Returned by POST /api/auth/login in the cookie variant.
 * The JWT is NOT in the body - it is sent only in the HttpOnly "accessToken" cookie.
 */
public record LoginResponseDto(UserResponseDto user) {
}
