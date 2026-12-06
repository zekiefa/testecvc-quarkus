package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/**
 * Teste puro da entidade Tenant (sem Quarkus).
 */
class TenantTest {

    @Test
    void createShouldSetStatusActive() {
        final var tenant = Tenant.create("Agência Teste", "hash-falso", "read,write", 60, 100000L, 30);

        assertEquals(Tenant.Status.ACTIVE, tenant.status);
        assertEquals("Agência Teste", tenant.name);
        assertEquals("hash-falso", tenant.apiKeyHash);
        assertEquals("read,write", tenant.scopes);
        assertEquals(60, tenant.rateLimitPerMin);
        assertEquals(100000L, tenant.creditLimitCents);
        assertEquals(30, tenant.paymentTermsDays);
    }

    @Test
    void createShouldRejectBlankName() {
        assertThrows(IllegalArgumentException.class,
                        () -> Tenant.create("   ", "hash", "read", 60, 0L, 30));
    }

    @Test
    void createShouldRejectBlankHash() {
        assertThrows(IllegalArgumentException.class,
                        () -> Tenant.create("Agência", "   ", "read", 60, 0L, 30));
    }

    @Test
    void hasShouldShouldReturnTrueForMatchingScope() {
        final var tenant = Tenant.create("Agência", "hash", "read,write", 60, 0L, 30);

        assertTrue(tenant.hasScope("read"));
        assertTrue(tenant.hasScope("write"));
        assertFalse(tenant.hasScope("admin"));
    }

    @Test
    void hasShouldShouldReturnFalseForNullScopes() {
        final var tenant = Tenant.create("Agência", "hash", null, 60, 0L, 30);

        assertFalse(tenant.hasScope("read"));
    }
}
