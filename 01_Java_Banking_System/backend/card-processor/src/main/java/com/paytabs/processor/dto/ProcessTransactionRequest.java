package com.paytabs.processor.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProcessTransactionRequest(
        @NotBlank(message = "Card number is required")
        @JsonAlias("card_number")
        String cardNumber,

        @NotBlank(message = "PIN is required")
        String pin,

        @NotBlank(message = "Transaction type is required")
        String type,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount
) {
}
