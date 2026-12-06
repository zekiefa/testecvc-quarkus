package br.com.cvc.evaluation.agency;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;

import java.util.UUID;

import org.apache.http.HttpStatus;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Teste de integração do TenantEndpoint (QuarkusTest).
 * Cobre a criação de agências com persistência real e autenticação por API key.
 */
@QuarkusTest
class TenantEndpointTest {

    @Test
    void createShouldReturn201WithApiKey() {
        final var name = "Agência Integração " + UUID.randomUUID();

        given().contentType(ContentType.JSON)
                        .body("{\"name\":\"" + name + "\",\"scopes\":\"read,write\","
                                        + "\"rateLimitPerMin\":60,\"creditLimitCents\":100000}")
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_CREATED)
                        .body("id", notNullValue())
                        .body("name", org.hamcrest.Matchers.is(name))
                        .body("apiKey", notNullValue())
                        .body("scopes", org.hamcrest.Matchers.is("read,write"));
    }

    @Test
    void createShouldRejectMissingName() {
        given().contentType(ContentType.JSON)
                        .body("{\"scopes\":\"read\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_BAD_REQUEST);
    }

    @Test
    void createShouldRejectDuplicateName() {
        final var name = "Agência Duplicada " + UUID.randomUUID();

        given().contentType(ContentType.JSON)
                        .body("{\"name\":\"" + name + "\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_CREATED);

        given().contentType(ContentType.JSON)
                        .body("{\"name\":\"" + name + "\"}")
                        .when().post("/v2/tenants")
                        .then().statusCode(HttpStatus.SC_BAD_REQUEST);
    }

}
