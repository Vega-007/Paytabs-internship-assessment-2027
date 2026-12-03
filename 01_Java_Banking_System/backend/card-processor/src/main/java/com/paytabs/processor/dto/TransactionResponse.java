package com.paytabs.processor.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionResponse(
        String status,
        String respCode,
        BigDecimal balance,
        String message,
        String transactionId
) {
    public static TransactionResponse success(BigDecimal balance, String transactionId) {
        return new TransactionResponse("SUCCESS", "00", balance, "Transaction successful", transactionId);
    }

    public static TransactionResponse failed(String respCode, String message, String transactionId) {
        return new TransactionResponse("FAILED", respCode, null, message, transactionId);
    }
}
