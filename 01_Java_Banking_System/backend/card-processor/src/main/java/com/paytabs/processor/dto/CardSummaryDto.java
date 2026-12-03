package com.paytabs.processor.dto;

import com.paytabs.processor.model.CardStatus;

import java.math.BigDecimal;

public record CardSummaryDto(
        String cardNumber,
        String maskedCardNumber,
        String cardHolder,
        BigDecimal balance,
        CardStatus status
) {
}
