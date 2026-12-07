package br.com.cvc.evaluation.endpoint;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.booking.Booking;
import br.com.cvc.evaluation.booking.BookingCreationService;
import br.com.cvc.evaluation.booking.BookingRepository;
import br.com.cvc.evaluation.booking.BookingStatus;
import br.com.cvc.evaluation.booking.dto.CreateBookingRequest;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

/**
 * GET /v2/bookings do serviço: reservas do nosso domínio por tenant autenticado.
 * O holdId do broker não aparece na resposta.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
@TestSecurity(user = "agencia", roles = "user")
class V2BookingsEndpointTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    BookingCreationService bookingService;

    @Inject
    BookingRepository bookings;

    private record TenantCreated(UUID id, String apiKey) {
    }

    private TenantCreated newTenant() {
        final var body = given().contentType(ContentType.JSON)
                        .body("{\"name\":\"Reserva " + UUID.randomUUID() + "\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(201)
                        .extract();
        return new TenantCreated(UUID.fromString(body.path("id").toString()), body.path("apiKey"));
    }

    private Booking bookingFor(final UUID tenantId) {
        final var request = new CreateBookingRequest(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 1);
        final var booking = bookingService.create(request, "v2-booking-" + UUID.randomUUID(),
                        "usuario", tenantId).booking();
        QuarkusTransaction.requiringNew().run(() -> {
            final var managed = bookings.findById(booking.id);
            managed.tenantId = tenantId;
            managed.status = BookingStatus.CONFIRMED;
        });
        return booking;
    }

    @Test
    void shouldListOwnBookingsWithPriceAndCommission() {
        final var tenant = newTenant();
        bookingFor(tenant.id());

        given().header("X-Api-Key", tenant.apiKey())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(1))
                        .body("[0].id", notNullValue())
                        .body("[0].status", is("CONFIRMED"))
                        .body("[0].totalAmount", notNullValue())
                        .body("[0].commissionAmount", notNullValue())
                        .body("[0].holdId", org.hamcrest.Matchers.nullValue());
    }

    @Test
    void shouldNotSeeAnotherTenantBookings() {
        final var a = newTenant();
        final var b = newTenant();
        bookingFor(a.id());

        given().header("X-Api-Key", b.apiKey())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldFilterByStatus() {
        final var tenant = newTenant();
        bookingFor(tenant.id());

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("status", "CONFIRMED")
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(1));

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("status", "CANCELLED")
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldRequireApiKey() {
        given().when().get("/v2/bookings")
                        .then().statusCode(401);
    }

    @Test
    void shouldFilterByPeriod() {
        final var tenant = newTenant();
        bookingFor(tenant.id());

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(1));

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("checkIn", CHECK_IN.plusDays(30).toString())
                        .queryParam("checkOut", CHECK_OUT.plusDays(30).toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }
}
