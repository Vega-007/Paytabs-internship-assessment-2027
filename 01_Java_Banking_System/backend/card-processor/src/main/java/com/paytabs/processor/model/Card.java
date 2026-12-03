package com.paytabs.processor.model;

import java.math.BigDecimal;

public class Card {

    private final String cardNumber;
    private final String cardHolder;
    private final String pinHash;
    private BigDecimal balance;
    private CardStatus status;

    public Card(String cardNumber, String cardHolder, String pinHash, BigDecimal balance, CardStatus status) {
        this.cardNumber = cardNumber;
        this.cardHolder = cardHolder;
        this.pinHash = pinHash;
        this.balance = balance;
        this.status = status;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public String getCardHolder() {
        return cardHolder;
    }

    public String getPinHash() {
        return pinHash;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public CardStatus getStatus() {
        return status;
    }

    public void setStatus(CardStatus status) {
        this.status = status;
    }
}
