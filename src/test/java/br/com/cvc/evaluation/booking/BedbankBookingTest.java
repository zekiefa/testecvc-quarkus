package br.com.cvc.evaluation.booking;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.booking.dto.CreateBookingRequest;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Teste de integração do modo bedbank (apiClientId != null): hold/confirm no broker
 * em vez de inventário local (ADR-005, M5.2).
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class BedbankBookingTest {

    @jakarta.inject.Inject
    br.com.cvc.evaluation.agency.TenantService tenantService;

    private java.util.UUID tenantId;

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    BookingCreationService service;

    @org.junit.jupiter.api.BeforeEach
    void setupTenant() {
        tenantId = tenantService.createTenant("Bedbank " + java.util.UUID.randomUUID(),
                        "chave-bedbank-" + java.util.UUID.randomUUID(), "read", 60, 0L, 30).id;
    }

    @Test
    void bedbankBookingShouldUseHoldAndConfirm() {
        final var request = new CreateBookingRequest(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var key = "bedbank-" + UUID.randomUUID();

        final var result = service.create(request, key, "usuario", tenantId);

        assertAll("bedbank-booking",
                        () -> assertNotNull(result.booking().id),
                        () -> assertEquals(key, result.booking().idempotencyKey),
                        () -> assertNotNull(result.booking().holdId,
                                        "modo bedbank deve gravar o holdId do broker"),
                        () -> assertEquals(UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d"),
                                        result.booking().holdId));
    }

    @Test
    void bedbankBookingShouldBeIdempotent() {
        final var request = new CreateBookingRequest(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var key = "bedbank-replay-" + UUID.randomUUID();

        final var first = service.create(request, key, "usuario", tenantId);
        final var second = service.create(request, key, "usuario", tenantId);

        assertAll("bedbank-idempotent",
                        () -> assertEquals(first.booking().id, second.booking().id),
                        () -> assertEquals(false, second.created()));
    }
}
