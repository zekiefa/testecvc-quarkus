package br.com.cvc.evaluation.catalog;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.cvc.evaluation.broker.BrokerQuoteClient;
import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;
import br.com.cvc.evaluation.exceptions.HotelNotFoundException;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

/**
 * Teste do BrokerCatalog com foco nos métodos hold/confirm (ADR-005).
 */
@QuarkusTest
class BrokerCatalogTest {

    @InjectMock
    BrokerQuoteClient brokerClient;

    @Inject
    BrokerCatalog catalog;

    private static final UUID HOLD_ID = UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d");
    private static final Instant EXPIRES_AT = Instant.parse("2027-04-13T12:00:00Z");

    @Test
    void holdSuccess() {
        when(this.brokerClient.hold(any(HoldRequest.class)))
                        .thenReturn(new HoldResponse(HOLD_ID, EXPIRES_AT, 3));

        final var result = this.catalog.hold(1L, 1L, 1L, 1L,
                        LocalDate.of(2027, 4, 10), LocalDate.of(2027, 4, 13), 2);

        assertAll("hold-success",
                        () -> assertEquals(HOLD_ID, result.holdId()),
                        () -> assertEquals(EXPIRES_AT, result.expiresAt()),
                        () -> assertEquals(3, result.nightsCount()),
                        () -> verify(this.brokerClient).hold(any(HoldRequest.class)));
    }

    @Test
    void holdBrokerFailure() {
        when(this.brokerClient.hold(any(HoldRequest.class)))
                        .thenThrow(new RuntimeException("broker down"));

        assertThrows(BrokerUnavailableException.class,
                        () -> this.catalog.hold(1L, 1L, 1L, 1L,
                                        LocalDate.of(2027, 4, 10), LocalDate.of(2027, 4, 13), 2));
    }

    @Test
    void confirmHoldSuccess() {
        when(this.brokerClient.confirmHold(HOLD_ID)).thenReturn(new HoldResponse(HOLD_ID, EXPIRES_AT, 3));

        this.catalog.confirmHold(HOLD_ID);

        verify(this.brokerClient).confirmHold(HOLD_ID);
    }

    @Test
    void confirmHoldExpired() {
        when(this.brokerClient.confirmHold(HOLD_ID))
                        .thenThrow(new BrokerUnavailableException("hold expired"));

        assertThrows(BrokerUnavailableException.class, () -> this.catalog.confirmHold(HOLD_ID));
    }

    @Test
    void confirmHoldHotelNotFound() {
        when(this.brokerClient.confirmHold(HOLD_ID))
                        .thenThrow(new HotelNotFoundException("hotel not found"));

        assertThrows(HotelNotFoundException.class, () -> this.catalog.confirmHold(HOLD_ID));
    }
}
