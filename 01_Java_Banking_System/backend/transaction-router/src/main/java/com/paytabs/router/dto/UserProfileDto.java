package com.paytabs.router.dto;

import com.paytabs.router.model.Role;

public record UserProfileDto(
        String username,
        String fullName,
        Role role,
        String maskedCardNumber,
        String cardStatus
) {
}
