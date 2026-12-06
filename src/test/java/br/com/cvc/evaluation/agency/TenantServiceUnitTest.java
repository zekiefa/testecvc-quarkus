package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Teste puro de unidade para TenantService (sem Quarkus).
 * Cobre authenticate() e createTenant().
 */
class TenantServiceUnitTest {

    private final TenantRepository repository = mock(TenantRepository.class);
    private final TenantService service = new TenantService(repository);

    private static final String HASH_VALIDO = "hash-valido";
    private static final String HASH_INVALIDO = "hash-invalido";

    @Test
    void authenticateShouldReturnTenantForValidKey() {
        final var tenant = new Tenant();
        tenant.id = UUID.randomUUID();
        tenant.apiKeyHash = HASH_VALIDO;
        tenant.status = Tenant.Status.ACTIVE;
        when(repository.findByApiKeyHash(HASH_VALIDO)).thenReturn(tenant);

        final var result = service.authenticate(HASH_VALIDO);

        assertEquals(Tenant.Status.ACTIVE, result.status);
        verify(repository).findByApiKeyHash(HASH_VALIDO);
    }

    @Test
    void authenticateShouldThrowForInvalidKey() {
        when(repository.findByApiKeyHash(HASH_INVALIDO)).thenReturn(null);

        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate(HASH_INVALIDO));
    }

    @Test
    void authenticateShouldThrowForMissingKey() {
        assertThrows(IllegalArgumentException.class,
                        () -> service.authenticate(null));
        assertThrows(IllegalArgumentException.class,
                        () -> service.authenticate(""));
        assertThrows(IllegalArgumentException.class,
                        () -> service.authenticate("   "));
    }

    @Test
    void authenticateShouldThrowForInactiveTenant() {
        final var tenant = new Tenant();
        tenant.apiKeyHash = HASH_INVALIDO;
        tenant.status = Tenant.Status.INACTIVE;
        when(repository.findByApiKeyHash(HASH_INVALIDO)).thenReturn(tenant);

        assertThrows(IllegalArgumentException.class,
                        () -> service.authenticate(HASH_INVALIDO));
    }

    @Test
    void createTenantShouldCreateAndPersist() {
        when(repository.count("name", "Agência Teste")).thenReturn(0L);
        when(repository.save(any(Tenant.class))).thenAnswer(i -> i.getArgument(0));

        final var tenant = service.createTenant("Agência Teste", "nova-chave", "read,write", 60, 100000L, 30);

        assertNotNull(tenant.id);
        assertEquals("Agência Teste", tenant.name);
        assertEquals(Tenant.Status.ACTIVE, tenant.status);
        assertEquals(60, tenant.rateLimitPerMin);
        assertEquals(100000L, tenant.creditLimitCents);
        assertEquals(30, tenant.paymentTermsDays);
        verify(repository).save(any(Tenant.class));
    }

    @Test
    void createTenantShouldThrowForDuplicateName() {
        final var existing = new Tenant();
        existing.id = UUID.randomUUID();
        existing.apiKeyHash = "hash-qualquer";
        existing.name = "Agência Duplicada";
        existing.status = Tenant.Status.ACTIVE;
        existing.scopes = "read";
        existing.rateLimitPerMin = 60;
        existing.creditLimitCents = 0L;
        when(repository.count("name", "Agência Duplicada")).thenReturn(1L);

        assertThrows(IllegalArgumentException.class,
                        () -> service.createTenant("Agência Duplicada", "outra-chave", "read", 60, 0L, 30));
    }

    @Test
    void authenticateShouldVerifyRepositoryCalled() {
        when(repository.findByApiKeyHash(anyString())).thenReturn(null);

        try {
            service.authenticate("qualquer");
        } catch (Exception e) {
            // esperado
        }
        verify(repository).findByApiKeyHash("qualquer");
    }
}
