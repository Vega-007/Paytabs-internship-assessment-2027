package com.paytabs.router.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ProcessorTransactionRecord(
        String transactionId,
        String cardNumber,
        String type,
        BigDecimal amount,
        String status,
        Instant timestamp,
        String responseCode,
        String message
) {
}
