package br.com.cvc.evaluation.agency;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Autenticação de agência via API key (ADR-005). A chave em claro é recebida no header
 * {@code X-Api-Key}; o banco guarda apenas o hash SHA-256.
 */
@ApplicationScoped
public class TenantService {

    private final TenantRepository repository;

    public TenantService(final TenantRepository repository) {
        this.repository = repository;
    }

    /**
     * Valida a API key em claro e retorna o tenant, ou lança 401.
     *
     * @throws InvalidRequestException se a chave for inválida, ausente ou o tenant inativo
     */
    public Tenant authenticate(final String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new InvalidRequestException("X-Api-Key header is required");
        }
        final var tenant = this.repository.findByApiKeyHash(hash(apiKey));
        if (tenant == null) {
            throw new InvalidRequestException("invalid API key");
        }
        if (tenant.status != Tenant.Status.ACTIVE) {
            throw new InvalidRequestException("agency is inactive");
        }
        return tenant;
    }

    /**
     * Cria uma agência com a API key em claro; o banco guarda apenas o hash SHA-256.
     * A chave em claro é devolvida ao chamador para ser mostrada uma única vez.
     */
    @Transactional
    public Tenant createTenant(final String name, final String apiKey,
                    final String scopes, final int rateLimitPerMin, final long creditLimitCents,
                    final int paymentTermsDays) {
        if (this.repository.count("name", name) > 0) {
            throw new InvalidRequestException("agency already exists");
        }
        final var tenant = Tenant.create(name, hash(apiKey), scopes, rateLimitPerMin, creditLimitCents,
                        paymentTermsDays);
        tenant.persist();
        return tenant;
    }

    /** Hash SHA-256 da chave em claro. */
    private static String hash(final String apiKey) {
        try {
            final var digest = MessageDigest.getInstance("SHA-256");
            final var bytes = digest.digest(apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            final var hex = new StringBuilder(bytes.length * 2);
            for (final var b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 não disponível", e);
        }
    }
}
