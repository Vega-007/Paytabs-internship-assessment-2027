package com.paytabs.router.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionViewDto(
        String transactionId,
        String cardNumber,
        String maskedCardNumber,
        String type,
        BigDecimal amount,
        String status,
        Instant timestamp,
        String responseCode,
        String message
) {
}
