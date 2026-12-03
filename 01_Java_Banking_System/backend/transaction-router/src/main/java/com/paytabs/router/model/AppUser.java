package com.paytabs.router.model;

public record AppUser(
        String username,
        String passwordHash,
        String fullName,
        Role role,
        String cardNumber
) {
}
