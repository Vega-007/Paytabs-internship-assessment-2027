package com.paytabs.router.exception;

public class CardProcessorUnavailableException extends RuntimeException {

    public CardProcessorUnavailableException(String message) {
        super(message);
    }

    public CardProcessorUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
