package br.com.cvc.evaluation.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.agency.TenantService;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

/**
 * Teste puro de unidade para TenantAuthFilter (sem Quarkus).
 * Cobre a filtragem de chamadas para endpoints /v2/* com autenticação por API key.
 */
class TenantAuthFilterTest {

    private final TenantService tenantService = mock(TenantService.class);
    private final TenantAuthFilter filter = new TenantAuthFilter(tenantService);
    private final ContainerRequestContext context = mock(ContainerRequestContext.class);
    private final UriInfo uriInfo = mock(UriInfo.class);

    @Test
    void filterNonV2PathPassesThrough() throws Exception {
        when(uriInfo.getPath()).thenReturn("api/v1/bookings");
        when(context.getUriInfo()).thenReturn(uriInfo);

        filter.filter(context);

        verify(context).getUriInfo();
        // Não deve abortar a requisição para caminhos não /v2
    }

    @Test
    void filterV2PathWithValidKeyPasses() throws Exception {
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave-valida");
        when(tenantService.authenticate("chave-valida")).thenReturn(new Tenant());

        filter.filter(context);

        verify(context).getUriInfo();
        verify(context).getHeaderString("X-Api-Key");
        verify(tenantService).authenticate("chave-valida");
    }

    @Test
    void filterV2PathWithInvalidKeyAborts() throws Exception {
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave-invalida");
        when(tenantService.authenticate("chave-invalida"))
                        .thenThrow(new IllegalArgumentException("invalid API key"));

        filter.filter(context);

        verify(context).abortWith(org.mockito.ArgumentMatchers.any(Response.class));
    }

    @Test
    void filterV2PathWithMissingKeyAborts() throws Exception {
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn(null);
        when(tenantService.authenticate(null))
                        .thenThrow(new IllegalArgumentException("X-Api-Key header is required"));

        filter.filter(context);

        verify(context).abortWith(org.mockito.ArgumentMatchers.any(Response.class));
    }

    @Test
    void filterPathStartsWithV2IsTreatedAsBrokerPath() {
        // "v2/" sem barra inicial também deve ser tratado como caminho do broker
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave");
        when(tenantService.authenticate("chave")).thenReturn(new Tenant());

        filter.filter(context);

        verify(context).getUriInfo();
        verify(context).getHeaderString("X-Api-Key");
    }

    @Test
    void filterOtherPathsAreIgnored() throws Exception {
        // Caminhos que não começam com "v2/" devem ser ignorados
        when(uriInfo.getPath()).thenReturn("api/v1/bookings");
        when(context.getUriInfo()).thenReturn(uriInfo);

        filter.filter(context);

        // Não deve chamar authenticate para caminhos não /v2
        verify(context).getUriInfo();
    }
}
