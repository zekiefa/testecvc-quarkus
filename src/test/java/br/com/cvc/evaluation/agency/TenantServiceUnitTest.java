package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.MessageDigest;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Teste puro de unidade para TenantService (sem Quarkus).
 * Cobre authenticate() e a validação de duplicata de createTenant().
 *
 * <p>O caminho de sucesso de createTenant() chama {@code tenant.persist()}, que exige
 * Quarkus/EntityManager; esse caminho é coberto pelos testes de integração.</p>
 */
class TenantServiceUnitTest {

    private final TenantRepository repository = mock(TenantRepository.class);
    private final TenantService service = new TenantService(repository);

    private static final String API_KEY_VALIDA = "chave-valida";
    private static final String API_KEY_INVALIDA = "chave-invalida";

    @Test
    void authenticateShouldReturnTenantForValidKey() {
        final var tenant = new Tenant();
        tenant.id = UUID.randomUUID();
        tenant.apiKeyHash = hash(API_KEY_VALIDA);
        tenant.status = Tenant.Status.ACTIVE;
        when(repository.findByApiKeyHash(hash(API_KEY_VALIDA))).thenReturn(tenant);

        final var result = service.authenticate(API_KEY_VALIDA);

        assertEquals(Tenant.Status.ACTIVE, result.status);
        verify(repository).findByApiKeyHash(hash(API_KEY_VALIDA));
    }

    @Test
    void authenticateShouldThrowForInvalidKey() {
        when(repository.findByApiKeyHash(anyString())).thenReturn(null);

        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate(API_KEY_INVALIDA));
    }

    @Test
    void authenticateShouldThrowForMissingKey() {
        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate(null));
        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate(""));
        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate("   "));
    }

    @Test
    void authenticateShouldThrowForInactiveTenant() {
        final var tenant = new Tenant();
        tenant.apiKeyHash = hash(API_KEY_INVALIDA);
        tenant.status = Tenant.Status.INACTIVE;
        when(repository.findByApiKeyHash(hash(API_KEY_INVALIDA))).thenReturn(tenant);

        assertThrows(InvalidRequestException.class,
                        () -> service.authenticate(API_KEY_INVALIDA));
    }

    @Test
    void createTenantShouldThrowForDuplicateName() {
        when(repository.count("name", "Agência Duplicada")).thenReturn(1L);

        assertThrows(InvalidRequestException.class,
                        () -> service.createTenant("Agência Duplicada", "outra-chave", "read", 60, 0L, 30));
    }

    private static String hash(final String apiKey) {
        try {
            final var digest = MessageDigest.getInstance("SHA-256");
            final var bytes = digest.digest(apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            final var hex = new StringBuilder(bytes.length * 2);
            for (final var b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (final Exception e) {
            throw new RuntimeException(e);
        }
    }
}
