package com.paytabs.processor.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PinHashServiceTest {

    private final PinHashService pinHashService = new PinHashService();

    @Test
    void hashPinProducesDeterministicSha256Hex() {
        String hash1 = pinHashService.hashPin("1234");
        String hash2 = pinHashService.hashPin("1234");

        assertNotNull(hash1);
        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2);
        assertNotEquals("1234", hash1);
    }

    @Test
    void matchesReturnsTrueForValidPinAndFalseForInvalidPin() {
        String storedHash = pinHashService.hashPin("1234");

        assertTrue(pinHashService.matches("1234", storedHash));
        assertFalse(pinHashService.matches("9999", storedHash));
        assertFalse(pinHashService.matches(null, storedHash));
    }
}
