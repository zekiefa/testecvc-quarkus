package br.com.cvc.evaluation.booking;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.booking.dto.CreateBookingRequest;
import br.com.cvc.evaluation.exceptions.InvalidRequestException;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Teste de integração do cancelamento por agência com reembolso proporcional
 * da comissão (ADR-005 / CDC art. 49).
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class CancelAgencyBookingTest {

    private java.util.UUID tenantId;

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    BookingCreationService service;

    @Inject
    BookingRepository repository;

    @Inject
    br.com.cvc.evaluation.agency.TenantService tenantService;

    @Inject
    jakarta.persistence.EntityManager entityManager;

    private java.util.UUID newTenant() {
        return tenantService.createTenant("Cancel " + UUID.randomUUID(),
                        "chave-cancel-" + UUID.randomUUID(), "read", 60, 0L, 30).id;
    }

    @org.junit.jupiter.api.BeforeEach
    void setupTenant() {
        tenantId = newTenant();
    }

    private Booking createConfirmedBooking() {
        final var request = new CreateBookingRequest(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var key = "cancel-" + UUID.randomUUID();
        return service.create(request, key, "usuario", tenantId).booking();
    }

    @Test
    void cancelWithinSevenDaysShouldRefundFullCommission() {
        final var booking = createConfirmedBooking();
        final var tenantId = newTenant();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = tenantId;
            managed.commissionAmount = java.math.BigDecimal.valueOf(300);
        });

        final var cancelled = service.cancelAgencyBooking(booking.id, tenantId);

        assertAll("cancel-full-refund",
                        () -> assertEquals(BookingStatus.CANCELLED, cancelled.status),
                        () -> assertNotNull(cancelled.refundedAt),
                        () -> assertEquals("cancelamento_agencia", cancelled.refundReason),
                        () -> assertEquals(300, cancelled.refundAmountCents));
    }

    @Test
    void cancelOutsideSevenDaysShouldRefundProportional() {
        final var booking = createConfirmedBooking();
        final var tenantId = newTenant();
        // criada há 30 dias: fora da janela de arrependimento, check-in no futuro
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = tenantId;
            managed.commissionAmount = java.math.BigDecimal.valueOf(300);
            managed.checkIn = java.time.LocalDate.now().plusDays(5);
            managed.checkOut = java.time.LocalDate.now().plusDays(8);
        });
        // createdAt é @Column(updatable = false): só SQL nativo o altera.
        QuarkusTransaction.requiringNew().run(() -> entityManager
                        .createNativeQuery("UPDATE booking SET created_at = ?1 WHERE id = ?2")
                        .setParameter(1, java.time.Instant.now().minus(java.time.Duration.ofDays(30)))
                        .setParameter(2, booking.id)
                        .executeUpdate());

        final var cancelled = service.cancelAgencyBooking(booking.id, tenantId);

        // 3 noites, nenhuma usada -> reembolso total proporcional
        assertEquals(300, cancelled.refundAmountCents);
    }

    @Test
    void cancelShouldThrowForUnknownBooking() {
        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void cancelShouldThrowForDifferentTenant() {
        final var booking = createConfirmedBooking();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = newTenant();
        });

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, newTenant()));
    }

    @Test
    void cancelShouldThrowForCheckedIn() {
        final var booking = createConfirmedBooking();
        final var tenantId = newTenant();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = tenantId;
            managed.status = BookingStatus.CHECKED_IN;
        });

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, tenantId));
    }

    @Test
    void cancelShouldThrowForAlreadyCancelled() {
        final var booking = createConfirmedBooking();
        final var tenantId = newTenant();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = tenantId;
            managed.status = BookingStatus.CANCELLED;
        });

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, tenantId));
    }

    @Test
    void cancelShouldThrowForCheckedOut() {
        final var booking = createConfirmedBooking();
        final var tenantId = newTenant();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = repository.findById(booking.id);
            managed.tenantId = tenantId;
            managed.status = BookingStatus.CHECKED_OUT;
        });

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, tenantId));
    }
}
