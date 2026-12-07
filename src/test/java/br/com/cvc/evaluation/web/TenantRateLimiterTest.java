package br.com.cvc.evaluation.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class TenantRateLimiterTest {

    @Test
    void windowShouldAllowUpToLimitThenReject() {
        final var limiter = new TenantRateLimiter();
        final var id = UUID.randomUUID();

        assertTrue(limiter.tryAcquire(id, 2));
        assertTrue(limiter.tryAcquire(id, 2));
        assertFalse(limiter.tryAcquire(id, 2));
    }

    @Test
    void differentTenantsShouldNotShareWindow() {
        final var limiter = new TenantRateLimiter();
        final var a = UUID.randomUUID();
        final var b = UUID.randomUUID();

        assertTrue(limiter.tryAcquire(a, 1));
        assertFalse(limiter.tryAcquire(a, 1));
        assertTrue(limiter.tryAcquire(b, 1));
    }

    @Test
    void zeroLimitMeansNoLimit() {
        final var limiter = new TenantRateLimiter();
        final var id = UUID.randomUUID();

        for (var i = 0; i < 100; i++) {
            assertTrue(limiter.tryAcquire(id, 0));
        }
    }
}
