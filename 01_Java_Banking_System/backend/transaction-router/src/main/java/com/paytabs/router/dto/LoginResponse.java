package com.paytabs.router.dto;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserProfileDto user
) {
}
