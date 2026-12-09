package br.com.cvc.evaluation.endpoint;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.broker.dto.V2QuoteRequest;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Teste do V2BookingEndpoint por injeção direta (sem passar pelo TenantAuthFilter,
 * que é coberto pelo TenantAuthFilterTest). Cobre os 6 endpoints do contrato v2.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
@TestSecurity(user = "agencia", roles = "user")
class V2BookingEndpointTest {

    private static final java.util.UUID TENANT_ID = java.util.UUID.randomUUID();

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    V2BookingEndpoint endpoint;

    @Inject
    br.com.cvc.evaluation.booking.BookingCreationService bookingService;

    @Inject
    br.com.cvc.evaluation.agency.TenantService tenantService;

    @Inject
    br.com.cvc.evaluation.booking.BookingRepository bookingRepository;

    @Inject
    br.com.cvc.evaluation.web.TenantContext tenantContext;

    @Test
    void searchShouldDelegate() {
        assertAll("search",
                        () -> assertNotNull(endpoint.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0,
                                        null, null)));
    }

    @Test
    void quoteShouldDelegate() {
        assertNotNull(endpoint.quote(new V2QuoteRequest(1L, 1L, 1L, CHECK_IN, CHECK_OUT, 1, 0)));
    }

    @Test
    void holdShouldDelegate() {
        assertNotNull(endpoint.hold(new br.com.cvc.evaluation.broker.dto.HoldRequest(
                        TENANT_ID, 1L, 1L, CHECK_IN, CHECK_OUT, 2)));
    }

    @Test
    void confirmHoldShouldDelegate() {
        assertNotNull(endpoint.confirmHold(
                        UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d"), null));
    }

    @Test
    void confirmHoldShouldReplicateTheBookingInOurDomain() {
        final var tenant = tenantService.createTenant("Replica " + UUID.randomUUID(),
                        "chave-replica-" + UUID.randomUUID(), "read,write", 60, 0L, 30);
        tenantContext.set(tenant);
        final var holdId = UUID.randomUUID();
        final var request = new br.com.cvc.evaluation.broker.dto.HoldRequest(
                        tenant.id, 1L, 1L, CHECK_IN, CHECK_OUT, 1, 1L, 1, 0);

        assertNotNull(endpoint.confirmHold(holdId, request));
        final var bookings = bookingRepository.findByTenant(tenant.id, CHECK_IN, CHECK_OUT, null);
        assertEquals(1, bookings.size(), "a reserva deve existir no domínio do serviço");
        assertEquals("hold:" + holdId, bookings.get(0).idempotencyKey);
    }



    @Test
    void cancelShouldDelegate() {
        final var tenant = tenantService.createTenant("Cancel Endpoint " + UUID.randomUUID(),
                        "chave-cancel-ep-" + UUID.randomUUID(), "read", 60, 0L, 30);
        final var request = new br.com.cvc.evaluation.booking.dto.CreateBookingRequest(
                        1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var booking = bookingService.create(request, "cancel-ep-" + UUID.randomUUID(),
                        "usuario", tenant.id).booking();
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() -> {
            final var managed = bookingRepository.findById(booking.id);
            managed.tenantId = tenant.id;
            managed.commissionAmount = java.math.BigDecimal.valueOf(300);
        });

        final var response = endpoint.cancel(booking.id, tenant.id);

        assertNotNull(response);
    }
}
