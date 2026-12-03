package com.paytabs.router.dto;

import java.math.BigDecimal;

public record CustomerBalanceDto(
        String cardHolder,
        String maskedCardNumber,
        BigDecimal balance,
        String status
) {
}
