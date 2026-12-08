package br.com.cvc.evaluation.endpoint;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

/**
 * O contrato é servido como está escrito em {@code openapi/service-v2.yaml} — nada é
 * gerado por anotação. Se alguém remover uma rota do arquivo, este teste cai.
 */
@QuarkusTest
class OpenApiContractTest {

    @Test
    void servesTheHandWrittenContract() {
        final var body = given().when().get("/q/openapi")
                        .then().statusCode(200)
                        .extract().asString();

        for (final var path : new String[] { "/v2/tenants", "/v2/search", "/v2/quotes",
                        "/v2/holds", "/v2/holds/{holdId}/confirm", "/v2/bookings",
                        "/v2/bookings/{id}/cancel", "/v2/invoices" }) {
            if (!body.contains(path)) {
                throw new AssertionError("contrato servido nao contem " + path);
            }
        }
    }

    @Test
    void contractDeclaresAuthAndProblemDetails() {
        given().when().get("/q/openapi")
                        .then().statusCode(200)
                        .body(containsString("X-Api-Key"))
                        .body(containsString("ProblemDetail"));
    }
}
