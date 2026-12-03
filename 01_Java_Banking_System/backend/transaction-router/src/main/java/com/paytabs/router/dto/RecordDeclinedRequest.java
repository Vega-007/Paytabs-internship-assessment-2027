package com.paytabs.router.dto;

import java.math.BigDecimal;

public record RecordDeclinedRequest(
        String cardNumber,
        String type,
        BigDecimal amount,
        String responseCode,
        String message
) {
}
