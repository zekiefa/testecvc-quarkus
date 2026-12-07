package br.com.cvc.evaluation.agency;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

/**
 * GET /v2/invoices — faturas do tenant autenticado, lidas do InvoiceService.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
@TestSecurity(user = "agencia", roles = "user")
class InvoiceEndpointTest {

    @Inject
    InvoiceService invoiceService;

    private record TenantCreated(UUID id, String apiKey) {
    }

    private TenantCreated newTenant() {
        final var body = given().contentType(ContentType.JSON)
                        .body("{\"name\":\"Fatura " + UUID.randomUUID() + "\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(201)
                        .extract();
        return new TenantCreated(UUID.fromString(body.path("id").toString()), body.path("apiKey"));
    }

    @Test
    void shouldListInvoicesOfAuthenticatedTenant() {
        final var tenant = newTenant();
        invoiceService.generateOrGet(tenant.id(), "2027-04");

        given().header("X-Api-Key", tenant.apiKey())
                        .when().get("/v2/invoices")
                        .then().statusCode(200)
                        .body("size()", is(1))
                        .body("[0].month", is("2027-04"))
                        .body("[0].status", is("OPEN"))
                        .body("[0].id", notNullValue());
    }

    @Test
    void shouldNotSeeAnotherTenantInvoice() {
        final var a = newTenant();
        final var b = newTenant();
        invoiceService.generateOrGet(a.id(), "2027-04");

        given().header("X-Api-Key", b.apiKey())
                        .when().get("/v2/invoices")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldFilterByMonth() {
        final var tenant = newTenant();
        invoiceService.generateOrGet(tenant.id(), "2027-04");

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("month", "2027-04")
                        .when().get("/v2/invoices")
                        .then().statusCode(200)
                        .body("size()", is(1));

        given().header("X-Api-Key", tenant.apiKey())
                        .queryParam("month", "2027-05")
                        .when().get("/v2/invoices")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldRequireApiKey() {
        given().when().get("/v2/invoices")
                        .then().statusCode(401);
    }
}
