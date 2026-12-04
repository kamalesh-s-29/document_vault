package com.develoer.document_vault.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    @Test
    void blocksAfterTheLimitAndAllowsAgainAfterTheWindow() {
        RateLimiter limiter = new RateLimiter(3, 1000);

        assertTrue(limiter.allow("ip", 0));
        assertTrue(limiter.allow("ip", 10));
        assertTrue(limiter.allow("ip", 20));
        assertFalse(limiter.allow("ip", 30));
        assertTrue(limiter.allow("ip", 1000));
    }

    @Test
    void keepsEachKeySeparate() {
        RateLimiter limiter = new RateLimiter(1, 1000);

        assertTrue(limiter.allow("a", 0));
        assertFalse(limiter.allow("a", 1));
        assertTrue(limiter.allow("b", 1));
    }
}
