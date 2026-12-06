package br.com.cvc.evaluation.booking;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.catalog.BrokerCatalog;
import br.com.cvc.evaluation.booking.Booking;
import br.com.cvc.evaluation.booking.BookingCreationService;
import br.com.cvc.evaluation.booking.BookingRepository;
import br.com.cvc.evaluation.exceptions.InvalidRequestException;
import br.com.cvc.evaluation.service.provider.BookingSettings;

/**
 * Teste puro de unidade para BookingCreationService.cancelAgencyBooking() (sem Quarkus).
 * Cobre o cancelamento de reservas por agência com reembolso proporcional (ADR-005).
 */
class BookingCreationServiceCancelTest {

    private final BookingRepository repository = mock(BookingRepository.class);
    private final BrokerCatalog catalog = mock(BrokerCatalog.class);
    private final BookingSettings settings = mock(BookingSettings.class);
    private final BookingCreationService service = new BookingCreationService(repository, catalog, null, settings);

    @Test
    void cancelAgencyBookingShouldCancelAndRefund() {
        final var booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.tenantId = UUID.randomUUID();
        booking.status = BookingStatus.CONFIRMED;
        booking.createdAt = Instant.now().minusSeconds(1000);
        booking.checkIn = LocalDate.of(2027, 4, 12);
        booking.checkOut = LocalDate.of(2027, 4, 15);
        booking.commissionAmount = BigDecimal.valueOf(300);
        booking.commissionCurrency = "BRL";

        when(repository.findById(booking.id)).thenReturn(Optional.of(booking));

        final var result = service.cancelAgencyBooking(booking.id, booking.tenantId);

        assertAll("cancel-agency-booking",
                        () -> assertEquals(BookingStatus.CANCELLED, result.status),
                        () -> assertNotNull(result.refundedAt),
                        () -> assertEquals("cancelamento_agencia", result.refundReason),
                        () -> verify(repository).persist(booking));
    }

    @Test
    void cancelAgencyBookingShouldThrowForNonExistingBooking() {
        when(repository.findById(UUID.randomUUID())).thenReturn(Optional.empty());

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void cancelAgencyBookingShouldThrowForDifferentTenant() {
        final var booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.tenantId = UUID.randomUUID();
        booking.status = BookingStatus.CONFIRMED;
        booking.createdAt = Instant.now().minusSeconds(1000);
        booking.checkIn = LocalDate.of(2027, 4, 12);
        booking.checkOut = LocalDate.of(2027, 4, 15);
        booking.commissionAmount = BigDecimal.valueOf(300);
        booking.commissionCurrency = "BRL";

        when(repository.findById(booking.id)).thenReturn(Optional.of(booking));

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, UUID.randomUUID()));
    }

    @Test
    void cancelAgencyBookingShouldThrowForCheckedIn() {
        final var booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.tenantId = UUID.randomUUID();
        booking.status = BookingStatus.CHECKED_IN;
        booking.createdAt = Instant.now().minusSeconds(1000);
        booking.checkIn = LocalDate.of(2027, 4, 12);
        booking.checkOut = LocalDate.of(2027, 4, 15);
        booking.commissionAmount = BigDecimal.valueOf(300);
        booking.commissionCurrency = "BRL";

        when(repository.findById(booking.id)).thenReturn(Optional.of(booking));

        assertThrows(InvalidRequestException.class,
                        () -> service.cancelAgencyBooking(booking.id, booking.tenantId));
    }
}
