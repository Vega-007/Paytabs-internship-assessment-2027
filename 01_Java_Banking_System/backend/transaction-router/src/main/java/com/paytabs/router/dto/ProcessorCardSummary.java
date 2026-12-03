package com.paytabs.router.dto;

import java.math.BigDecimal;

public record ProcessorCardSummary(
        String cardNumber,
        String maskedCardNumber,
        String cardHolder,
        BigDecimal balance,
        String status
) {
}
