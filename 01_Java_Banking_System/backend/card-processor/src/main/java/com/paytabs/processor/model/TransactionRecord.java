package com.paytabs.processor.model;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionRecord(
        String transactionId,
        String cardNumber,
        String type,
        BigDecimal amount,
        TransactionStatus status,
        Instant timestamp,
        String responseCode,
        String message
) {
}
