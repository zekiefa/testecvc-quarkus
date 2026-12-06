package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Teste puro de unidade para TenantService (sem Quarkus).
 * Cobre authenticate() e createTenant().
 */
class TenantServiceUnitTest {

    private final TenantRepositoryFake repository = new TenantRepositoryFake();
    private final TenantService service = new TenantService(repository);

    private static final String HASH_VALIDO = "hash-valido";
    private static final String HASH_INVALIDO = "hash-invalido";

    @Test
    void authenticateShouldReturnTenantForValidKey() {
        repository.add(HASH_VALIDO, Tenant.Status.ACTIVE);

        final var result = service.authenticate(HASH_VALIDO);

        assertEquals(Tenant.Status.ACTIVE, result.status);
    }

    @Test
    void authenticateShouldThrowForInvalidKey() {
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
        repository.add(HASH_INVALIDO, Tenant.Status.INACTIVE);

        assertThrows(IllegalArgumentException.class,
                        () -> service.authenticate(HASH_INVALIDO));
    }

    @Test
    void createTenantShouldCreateAndPersist() {
        final var tenant = service.createTenant("Agência Teste", "nova-chave", "read,write", 60, 100000L, 30);

        assertNotNull(tenant.id);
        assertEquals("Agência Teste", tenant.name);
        assertEquals(Tenant.Status.ACTIVE, tenant.status);
        assertEquals(60, tenant.rateLimitPerMin);
        assertEquals(100000L, tenant.creditLimitCents);
        assertEquals(30, tenant.paymentTermsDays);
        assertNotNull(repository.findByApiKeyHash(repository.hash("nova-chave")));
    }

    @Test
    void createTenantShouldThrowForDuplicateName() {
        repository.add("hash-qualquer", Tenant.Status.ACTIVE);
        repository.findAll().get(0).name = "Agência Duplicada";

        assertThrows(IllegalArgumentException.class,
                        () -> service.createTenant("Agência Duplicada", "outra-chave", "read", 60, 0L, 30));
    }

    private static final class TenantRepositoryFake implements TenantRepository {

        private final List<Tenant> tenants = new ArrayList<>();

        @Override
        public Tenant findByApiKeyHash(final String apiKeyHash) {
            return tenants.stream()
                            .filter(t -> apiKeyHash.equals(t.apiKeyHash))
                            .findFirst()
                            .orElse(null);
        }

        @Override
        public long count(final String field, final Object... params) {
            if ("name".equals(field) && params.length > 0) {
                final var name = (String) params[0];
                return tenants.stream()
                                .filter(t -> name.equals(t.name))
                                .count();
            }
            return 0L;
        }

        @Override
        public <S extends Tenant> S save(final S entity) {
            tenants.add(entity);
            return entity;
        }

        @Override
        public List<Tenant> findAll() {
            return new ArrayList<>(tenants);
        }

        public void add(final String apiKeyHash, final Tenant.Status status) {
            final var tenant = new Tenant();
            tenant.id = UUID.randomUUID();
            tenant.apiKeyHash = apiKeyHash;
            tenant.status = status;
            tenant.name = "Agência";
            tenant.scopes = "read";
            tenant.rateLimitPerMin = 60;
            tenant.creditLimitCents = 0L;
            tenants.add(tenant);
        }

        public String hash(final String apiKey) {
            try {
                final var digest = java.security.MessageDigest.getInstance("SHA-256");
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

        // Métodos não usados pelos testes: lançam UnsupportedOperationException
        @Override
        public <S extends Tenant> List<S> saveAll(final Iterable<? extends S> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Tenant> findById(final UUID id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existsById(final UUID id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Tenant> findAllById(final Iterable<? extends UUID> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteById(final UUID id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(final Tenant entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllById(final Iterable<? extends UUID> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAll() {
            throw new UnsupportedOperationException();
        }

        @Override
        public long count() {
            throw new UnsupportedOperationException();
        }
    }
}
