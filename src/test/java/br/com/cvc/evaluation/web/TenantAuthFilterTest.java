package br.com.cvc.evaluation.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.agency.Tenant;
import br.com.cvc.evaluation.agency.TenantService;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

/**
 * Teste do TenantAuthFilter (QuarkusTest para captura de cobertura).
 * Usa ContainerRequestContext mockado para simular a requisição.
 */
@QuarkusTest
class TenantAuthFilterTest {

    @InjectMock
    TenantService tenantService;

    @Inject
    TenantAuthFilter filter;

    private final ContainerRequestContext context = mock(ContainerRequestContext.class);
    private final UriInfo uriInfo = mock(UriInfo.class);

    @Test
    void filterNonV2PathPassesThrough() throws Exception {
        when(uriInfo.getPath()).thenReturn("api/v1/bookings");
        when(context.getUriInfo()).thenReturn(uriInfo);

        filter.filter(context);

        verify(context).getUriInfo();
    }

    @Test
    void filterV2PathWithValidKeyPasses() throws Exception {
        when(uriInfo.getPath()).thenReturn("/v2/quotes");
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
        when(uriInfo.getPath()).thenReturn("/v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave-invalida");
        when(tenantService.authenticate("chave-invalida"))
                        .thenThrow(new IllegalArgumentException("invalid API key"));

        filter.filter(context);

        verify(context).abortWith(any(Response.class));
    }

    @Test
    void filterV2PathWithMissingKeyAborts() throws Exception {
        when(uriInfo.getPath()).thenReturn("/v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn(null);
        when(tenantService.authenticate(null))
                        .thenThrow(new IllegalArgumentException("X-Api-Key header is required"));

        filter.filter(context);

        verify(context).abortWith(any(Response.class));
    }

    @Test
    void filterTenantsPathSkipsAuth() throws Exception {
        when(uriInfo.getPath()).thenReturn("/v2/tenants");
        when(context.getUriInfo()).thenReturn(uriInfo);

        filter.filter(context);

        verify(context).getUriInfo();
    }

    @Test
    void filterPathStartsWithV2IsTreatedAsBrokerPath() throws Exception {
        when(uriInfo.getPath()).thenReturn("/v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave");
        when(tenantService.authenticate("chave")).thenReturn(new Tenant());

        filter.filter(context);

        verify(context).getUriInfo();
        verify(context).getHeaderString("X-Api-Key");
    }

    @Test
    void filterPathWithoutLeadingSlashIsNormalized() throws Exception {
        when(uriInfo.getPath()).thenReturn("v2/quotes");
        when(context.getUriInfo()).thenReturn(uriInfo);
        when(context.getHeaderString("X-Api-Key")).thenReturn("chave");
        when(tenantService.authenticate("chave")).thenReturn(new Tenant());

        filter.filter(context);

        verify(tenantService).authenticate("chave");
    }
}
