package br.com.cvc.evaluation.web;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;

import java.util.UUID;

import org.apache.http.HttpStatus;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * O trace id vai e volta em qualquer endpoint, inclusive no v2 (API key).
 */
@QuarkusTest
class RequestIdFilterTest {

    private static final String UUID_V4 = "^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$";

    private static String tenantBody() {
        return "{\"name\":\"trace " + UUID.randomUUID() + "\"}";
    }

    @Test
    void echoesTheProvidedRequestId() {
        given().header(RequestIdFilter.HEADER, "abc-123")
                        .contentType(ContentType.JSON)
                        .body(tenantBody())
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_CREATED)
                        .header(RequestIdFilter.HEADER, is("abc-123"));
    }

    @Test
    void generatesOneWhenAbsent() {
        given().contentType(ContentType.JSON)
                        .body(tenantBody())
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_CREATED)
                        .header(RequestIdFilter.HEADER, matchesPattern(UUID_V4));
    }

    @Test
    void rejectsAValueThatCouldPoisonTheLog() {
        // valor com espaço/quebra não é aceito como id: gera um novo
        given().header(RequestIdFilter.HEADER, "id com espaco")
                        .contentType(ContentType.JSON)
                        .body(tenantBody())
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_CREATED)
                        .header(RequestIdFilter.HEADER, matchesPattern(UUID_V4));
    }

    @Test
    void errorCarriesTheSameTraceId() {
        // 400 de negócio: passa pelo EvaluationExceptionHandler, que inclui o traceId.
        final var response = given().header(RequestIdFilter.HEADER, "trace-do-erro")
                        .contentType(ContentType.JSON)
                        .body("{\"name\":\"\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_BAD_REQUEST)
                        .extract().response();

        final var header = response.header(RequestIdFilter.HEADER);
        final var body = response.asString();
        if (!body.contains(header)) {
            throw new AssertionError("corpo de erro nao carrega o traceId " + header);
        }
    }
}
