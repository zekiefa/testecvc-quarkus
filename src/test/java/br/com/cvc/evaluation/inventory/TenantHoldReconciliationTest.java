package br.com.cvc.evaluation.inventory;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.agency.TenantService;
import br.com.cvc.evaluation.booking.Booking;
import br.com.cvc.evaluation.booking.BookingCreationService;
import br.com.cvc.evaluation.booking.BookingRepository;
import br.com.cvc.evaluation.booking.BookingStatus;
import br.com.cvc.evaluation.booking.dto.CreateBookingRequest;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * M5.9 — reconciliação por agência: holds do broker × reservas confirmadas com holdId.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class TenantHoldReconciliationTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);
    private static final UUID HOLD_ID = UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d");

    @Inject
    TenantHoldReconciliationService service;

    @Inject
    TenantService tenantService;

    @Inject
    BookingCreationService bookingService;

    @Inject
    BookingRepository bookings;

    private UUID newTenant() {
        return tenantService.createTenant("Recon " + UUID.randomUUID(),
                        "chave-recon-" + UUID.randomUUID(), "read", 60, 0L, 30).id;
    }

    /** Reserva bedbank (holdId do stub) vinculada ao tenant e confirmada. */
    private Booking confirmedBooking(final UUID tenantId) {
        final var request = new CreateBookingRequest(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var booking = bookingService.create(request, "recon-" + UUID.randomUUID(),
                        "usuario", tenantId).booking();
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() -> {
            final var managed = bookings.findById(booking.id);
            managed.tenantId = tenantId;
            managed.status = BookingStatus.CONFIRMED;
        });
        return booking;
    }

    private void stubBrokerHold(final UUID holdId, final String status) {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/holds"))
                        .willReturn(okJson("[{\"holdId\":\"" + holdId + "\",\"roomTypeId\":1,"
                                        + "\"ratePlanId\":1,\"stayDate\":\"2027-04-10\",\"allotment\":1,"
                                        + "\"expiresAt\":\"2027-04-13T12:00:00Z\",\"status\":\"" + status
                                        + "\",\"confirmedAt\":null}]")));
    }

    @AfterEach
    void reset() {
        WireMockExtensions.resetToBaseStubs();
    }

    @Test
    void matchingHoldAndBookingShouldHaveNoDivergence() {
        final var tenantId = newTenant();
        confirmedBooking(tenantId);
        stubBrokerHold(HOLD_ID, "ACTIVE");

        final var result = service.reconcile();

        assertTrue(result.divergences().stream().noneMatch(d -> d.tenantId().equals(tenantId)));
    }

    @Test
    void brokerHoldWithoutBookingShouldBeReported() {
        final var tenantId = newTenant();
        final var otherHold = UUID.randomUUID();
        stubBrokerHold(otherHold, "ACTIVE");

        final var result = service.reconcile();

        final var mine = result.divergences().stream()
                        .filter(d -> d.tenantId().equals(tenantId)).toList();
        assertTrue(mine.stream().anyMatch(d -> d.holdId().equals(otherHold)
                        && d.kind().equals(TenantHoldReconciliationService.Divergence.HOLD_WITHOUT_BOOKING)));
    }

    @Test
    void bookingWithoutBrokerHoldShouldBeReported() {
        final var tenantId = newTenant();
        confirmedBooking(tenantId);
        // broker não tem holds
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/holds"))
                        .willReturn(okJson("[]")));

        final var result = service.reconcile();

        final var mine = result.divergences().stream()
                        .filter(d -> d.tenantId().equals(tenantId)).toList();
        assertTrue(mine.stream().anyMatch(d -> d.holdId().equals(HOLD_ID)
                        && d.kind().equals(TenantHoldReconciliationService.Divergence.BOOKING_WITHOUT_HOLD)));
    }

    @Test
    void brokerFailureShouldNotAbort() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v2/holds"))
                        .willReturn(com.github.tomakehurst.wiremock.client.WireMock
                                        .aResponse().withStatus(500)));

        assertTrue(service.reconcile() != null);
    }
}
