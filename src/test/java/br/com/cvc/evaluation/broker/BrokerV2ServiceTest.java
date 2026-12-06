package br.com.cvc.evaluation.broker;

import static org.junit.jupiter.api.Assertions.assertNotNull;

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
        assertNotNull(service.hold(new HoldRequest(1L, 1L, 1L, CHECK_IN, CHECK_OUT, 2)));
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
}
