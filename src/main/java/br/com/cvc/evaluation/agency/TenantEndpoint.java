package br.com.cvc.evaluation.agency;

import java.security.SecureRandom;

import jakarta.enterprise.context.RequestScoped;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Cadastro de agências (tenant) para o bedbank B2B (ADR-005).
 *
 * <p>Endpoint temporário: em produção o cadastro de agências virá de um processo de
 * onboarding com contrato e faturamento; aqui apenas cria a chave para permitir testes
 * reais com múltiplas agências.</p>
 */
@Path("/v2/tenants")
@RequestScoped
public class TenantEndpoint {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TenantRepository repository;

    public TenantEndpoint(final TenantRepository repository) {
        this.repository = repository;
    }

    /**
     * Cria uma agência e devolve a API key em claro **apenas nesta resposta**.
     *
     * <p>Corpo: {@code {"name": "...", "scopes": "read,write", "rateLimitPerMin": 60,
     * "creditLimitCents": 1000000}}. A chave é gerada automaticamente; após esta resposta
     * não é mais possível recuperá-la.</p>
     */
    @POST
    public Response create(final TenantRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new InvalidRequestException("name is required");
        }
        if (this.repository.count("name", request.name()) > 0) {
            throw new InvalidRequestException("agency already exists");
        }

        final var apiKey = generateKey();
        final var tenant = Tenant.create(request.name(), hash(apiKey),
                        request.scopes() != null ? request.scopes() : "read,write",
                        request.rateLimitPerMin(), request.creditLimitCents());
        tenant.persist();

        return Response.status(Response.Status.CREATED)
                        .entity(new TenantResponse(tenant.id, tenant.name, apiKey, tenant.scopes))
                        .build();
    }

    /** Gera uma API key de 32 caracteres hexadecimais. */
    private static String generateKey() {
        final var bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        final var hex = new StringBuilder(bytes.length * 2);
        for (final var b : bytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private static String hash(final String apiKey) {
        try {
            final var digest = java.security.MessageDigest.getInstance("SHA-256");
            final var hashBytes = digest.digest(apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            final var hex = new StringBuilder(hashBytes.length * 2);
            for (final var b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (final java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 não disponível", e);
        }
    }

    public record TenantRequest(String name, String scopes, Integer rateLimitPerMin,
                    Long creditLimitCents) {
    }

    public record TenantResponse(java.util.UUID id, String name, String apiKey, String scopes) {
    }
}
