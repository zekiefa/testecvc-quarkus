package br.com.cvc.evaluation.broker;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.V2QuoteRequest;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Teste de integração do BrokerV2Service (contrato v2 via WireMock).
 * Cobre a delegação e a tradução de falhas de todos os métodos.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class BrokerV2ServiceTest {

    private static final java.util.UUID TENANT_ID = java.util.UUID.randomUUID();

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    BrokerV2Service service;

    @Test
    void searchShouldDelegate() {
        assertNotNull(service.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0, null, null));
    }

    @Test
    void quoteShouldDelegate() {
        assertNotNull(service.quote(new V2QuoteRequest(1L, 1L, 1L, CHECK_IN, CHECK_OUT, 1, 0)));
    }

    @Test
    void holdShouldDelegate() {
        assertNotNull(service.hold(new HoldRequest(TENANT_ID, 1L, 1L, CHECK_IN, CHECK_OUT, 2)));
    }

    @Test
    void confirmHoldShouldDelegate() {
        final var holdId = UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d");

        assertNotNull(service.confirmHold(holdId));
    }

    @Test
    void listBookingsShouldDelegate() {
        assertNotNull(service.listBookings(null, null, null, null));
    }

    @Test
    void listInvoicesShouldDelegate() {
        assertNotNull(service.listInvoices(null, null, null));
    }

    // --- caminhos de erro (catch WebApplicationException) ---

    @Test
    void searchShouldMapBrokerError() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/search"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0, null, null));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }

    @Test
    void quoteShouldMapBrokerError() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v2/quotes"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.quote(new V2QuoteRequest(1L, 1L, 1L, CHECK_IN, CHECK_OUT, 1, 0)));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }

    @Test
    void holdShouldMapBrokerError() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v2/holds"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.hold(new HoldRequest(TENANT_ID, 1L, 1L, CHECK_IN, CHECK_OUT, 2)));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }

    @Test
    void confirmHoldShouldMapBrokerError() {
        final var holdId = UUID.randomUUID();
        WireMockExtensions.server().stubFor(post(urlPathEqualTo("/v2/holds/" + holdId + "/confirm"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.confirmHold(holdId));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }

    @Test
    void listBookingsShouldMapBrokerError() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/bookings"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.listBookings(null, null, null, null));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }

    @Test
    void listInvoicesShouldMapBrokerError() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/invoices"))
                        .willReturn(aResponse().withStatus(500)));
        try {
            assertThrows(jakarta.ws.rs.WebApplicationException.class,
                            () -> service.listInvoices(null, null, null));
        } finally {
            WireMockExtensions.resetToBaseStubs();
        }
    }
}
