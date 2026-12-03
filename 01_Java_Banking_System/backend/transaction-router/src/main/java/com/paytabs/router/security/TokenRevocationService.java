package com.paytabs.router.security;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenRevocationService {

    private final ConcurrentHashMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public void revoke(String tokenId, Instant expiresAt) {
        if (tokenId != null && expiresAt != null) {
            revokedTokens.put(tokenId, expiresAt);
            purgeExpired();
        }
    }

    public boolean isRevoked(String tokenId) {
        if (tokenId == null) {
            return true;
        }
        purgeExpired();
        return revokedTokens.containsKey(tokenId);
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        revokedTokens.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }
}
