package com.paytabs.processor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record RecordDeclinedTransactionRequest(
        @NotBlank(message = "Card number is required")
        String cardNumber,
        @NotBlank(message = "Transaction type is required")
        String type,
        @NotNull(message = "Amount is required")
        BigDecimal amount,
        @NotBlank(message = "Response code is required")
        String responseCode,
        @NotBlank(message = "Message is required")
        String message
) {
}
