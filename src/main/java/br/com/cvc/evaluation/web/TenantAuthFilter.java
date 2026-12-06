package br.com.cvc.evaluation.web;

import java.io.IOException;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import br.com.cvc.evaluation.agency.TenantService;

/**
 * Filtro de autenticação por API key para endpoints do bedbank v2 (ADR-005).
 *
 * <p>Intercepta requisições para caminhos {@code /v2/*}, valida o header {@code X-Api-Key}
 * contra o hash SHA-256 armazenado e armazena o tenant autenticado no contexto da
 * requisição para uso posterior pelos recursos.</p>
 */
@Provider
@ApplicationScoped
public class TenantAuthFilter implements ContainerRequestFilter {

    private static final String API_KEY_HEADER = "X-Api-Key";

    private final TenantService tenantService;

    public TenantAuthFilter(final TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @Override
    public void filter(final ContainerRequestContext requestContext) throws IOException {
        final var path = requestContext.getUriInfo().getPath();
        // /v2/tenants é o bootstrap: cria a agência que terá a API key.
        if (path == null || !path.startsWith("v2/") || path.startsWith("v2/tenants")) {
            return;
        }

        final var apiKey = requestContext.getHeaderString(API_KEY_HEADER);
        try {
            this.tenantService.authenticate(apiKey);
        } catch (final Exception e) {
            requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                            .entity("{\"type\":\"unauthorized\",\"detail\":\"" + e.getMessage() + "\"}")
                            .build());
        }
    }
}
