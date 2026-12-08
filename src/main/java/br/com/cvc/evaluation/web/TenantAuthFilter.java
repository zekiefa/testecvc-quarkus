package br.com.cvc.evaluation.web;

import java.io.IOException;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import br.com.cvc.evaluation.agency.TenantService;

/**
 * Filtro de autenticação por API key para endpoints do bedbank v2 (ADR-005).
 *
 * <p>Intercepta requisições para caminhos {@code /v2/*}, valida o header {@code X-Api-Key}
 * contra o hash SHA-256 armazenado e aplica o rate limit da agência (M5.7).</p>
 */
@Provider
@ApplicationScoped
@Priority(Priorities.AUTHENTICATION)
public class TenantAuthFilter implements ContainerRequestFilter {

    private static final String API_KEY_HEADER = "X-Api-Key";

    private final TenantService tenantService;
    private final TenantRateLimiter rateLimiter;
    private final TenantContext tenantContext;

    public TenantAuthFilter(final TenantService tenantService, final TenantRateLimiter rateLimiter,
                    final TenantContext tenantContext) {
        this.tenantService = tenantService;
        this.rateLimiter = rateLimiter;
        this.tenantContext = tenantContext;
    }

    @Override
    public void filter(final ContainerRequestContext requestContext) throws IOException {
        final var raw = requestContext.getUriInfo().getPath();
        // O container entrega o path com barra inicial (/v2/search); normaliza.
        final var path = raw == null ? "" : (raw.startsWith("/") ? raw.substring(1) : raw);
        // v2/tenants é o bootstrap: cria a agência que terá a API key.
        if (!path.startsWith("v2/") || path.startsWith("v2/tenants")) {
            return;
        }

        final var apiKey = requestContext.getHeaderString(API_KEY_HEADER);
        final br.com.cvc.evaluation.agency.Tenant tenant;
        try {
            tenant = this.tenantService.authenticate(apiKey);
        } catch (final Exception e) {
            requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                            .type("application/problem+json")
                            .entity("{\"type\":\"unauthorized\",\"title\":\"Unauthorized\","
                                            + "\"status\":401,\"detail\":\"" + e.getMessage() + "\"}")
                            .build());
            return;
        }

        final var allowed = this.rateLimiter.tryAcquire(tenant.id, tenant.rateLimitPerMin);
        if (!allowed) {
            requestContext.abortWith(Response.status(429)
                            .header("Retry-After", "60")
                            .type("application/problem+json")
                            .entity("{\"type\":\"rate_limited\",\"title\":\"Too Many Requests\","
                                            + "\"status\":429,\"detail\":\"rate limit exceeded\"}")
                            .build());
            return;
        }

        this.tenantContext.set(tenant);
    }
}
