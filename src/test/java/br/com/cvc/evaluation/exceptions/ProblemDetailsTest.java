package br.com.cvc.evaluation.exceptions;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

import java.util.UUID;

import org.apache.http.HttpStatus;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Todo erro da API sai como {@code application/problem+json} (RFC 7807), com um
 * {@code type} estável por classe de problema e um {@code detail} que diz o que corrigir.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class ProblemDetailsTest {

    private static final String TENANTS = "/v2/tenants";

    @Test
    void badRequestIsProblemJson() {
        given().contentType(ContentType.JSON)
                        .body("{\"scopes\":\"read\"}")
                        .when().post(TENANTS)
                        .then().statusCode(HttpStatus.SC_BAD_REQUEST)
                        .contentType("application/problem+json")
                        .body("type", notNullValue())
                        .body("title", notNullValue())
                        .body("status", is(HttpStatus.SC_BAD_REQUEST));
    }

    @Test
    void unauthorizedIsProblemJson() {
        given().when().get("/v2/invoices")
                        .then().statusCode(HttpStatus.SC_UNAUTHORIZED)
                        .contentType("application/problem+json")
                        .body("type", notNullValue())
                        .body("status", is(HttpStatus.SC_UNAUTHORIZED));
    }

    @Test
    void notFoundIsProblemJson() {
        given().header("X-Api-Key", "chave-inexistente")
                        .when().get("/v2/invoices")
                        .then().statusCode(HttpStatus.SC_UNAUTHORIZED)
                        .contentType("application/problem+json");
    }

    @Test
    void invalidTenantNameIsRejected() {
        given().contentType(ContentType.JSON)
                        .body("{\"name\":\"\"}")
                        .when().post(TENANTS)
                        .then().statusCode(HttpStatus.SC_BAD_REQUEST)
                        .contentType("application/problem+json");
    }
}
