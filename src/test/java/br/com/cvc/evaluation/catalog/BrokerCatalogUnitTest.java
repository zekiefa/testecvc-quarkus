package br.com.cvc.evaluation.catalog;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.broker.BrokerQuoteClient;
import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;
import br.com.cvc.evaluation.exceptions.HotelNotFoundException;
import br.com.cvc.evaluation.service.provider.BookingSettings;

/**
 * Teste puro de unidade para BrokerCatalog (sem Quarkus).
 * Cobre os métodos hold/confirmHold que não tinham teste de unidade.
 */
class BrokerCatalogUnitTest {

    private static final UUID HOLD_ID = UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d");
    private static final Instant EXPIRES_AT = Instant.parse("2027-04-13T12:00:00Z");

    private final BrokerQuoteClient client = mock(BrokerQuoteClient.class);
    private final BookingSettings settings = mock(BookingSettings.class);
    private final BrokerCatalog catalog = new BrokerCatalog(client, settings);

    @Test
    void holdSuccess() {
        when(client.hold(any(HoldRequest.class)))
                        .thenReturn(new HoldResponse(HOLD_ID, EXPIRES_AT, 3));

        final var result = catalog.hold(1L, 1L, 1L, 1L,
                        LocalDate.of(2027, 4, 10), LocalDate.of(2027, 4, 13), 2);

        assertAll("hold-success",
                        () -> assertEquals(HOLD_ID, result.holdId()),
                        () -> assertEquals(EXPIRES_AT, result.expiresAt()),
                        () -> assertEquals(3, result.nightsCount()),
                        () -> verify(client).hold(any(HoldRequest.class)));
    }

    @Test
    void holdBrokerFailure() {
        when(client.hold(any(HoldRequest.class)))
                        .thenThrow(new RuntimeException("broker down"));

        assertThrows(BrokerUnavailableException.class,
                        () -> catalog.hold(1L, 1L, 1L, 1L,
                                        LocalDate.of(2027, 4, 10), LocalDate.of(2027, 4, 13), 2));
    }

    @Test
    void confirmHoldSuccess() {
        when(client.confirmHold(HOLD_ID)).thenReturn(new HoldResponse(HOLD_ID, EXPIRES_AT, 3));

        catalog.confirmHold(HOLD_ID);

        verify(client).confirmHold(HOLD_ID);
    }

    @Test
    void confirmHoldExpired() {
        when(client.confirmHold(HOLD_ID))
                        .thenThrow(new BrokerUnavailableException("hold expired"));

        assertThrows(BrokerUnavailableException.class, () -> catalog.confirmHold(HOLD_ID));
    }

    @Test
    void confirmHoldHotelNotFound() {
        when(client.confirmHold(HOLD_ID))
                        .thenThrow(new HotelNotFoundException("hotel not found"));

        assertThrows(HotelNotFoundException.class, () -> catalog.confirmHold(HOLD_ID));
    }
}
