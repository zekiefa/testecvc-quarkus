package br.com.cvc.evaluation.operations;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;

import org.apache.http.HttpStatus;
import org.junit.jupiter.api.Test;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Contrato e operação (M3): o que um operador e um consumidor da API precisam enxergar
 * sem ler o código.
 */
@QuarkusTest
class OperationsEndpointTest {

    @Test
    void healthReportsUp() {
        given().when().get("/q/health")
                        .then().statusCode(HttpStatus.SC_OK)
                        .body("status", is("UP"));
    }

    @Test
    void readinessIncludesTheDatabaseCheck() {
        given().when().get("/q/health/ready")
                        .then().statusCode(HttpStatus.SC_OK)
                        .body("status", is("UP"))
                        .body("checks.name", hasItem(containsString("Database")));
    }

    @Test
    void openapiExposesTheHandWrittenV2Contract() {
        // Contrato-first: /q/openapi serve openapi/service-v2.yaml (scan desabilitado).
        given().when().get("/q/openapi?format=json")
                        .then().statusCode(HttpStatus.SC_OK)
                        .body("info.title", org.hamcrest.Matchers.containsString("Bedbank"))
                        .body("paths", hasKey("/v2/bookings"))
                        .body("paths", hasKey("/v2/bookings/{id}/cancel"))
                        .body("paths", hasKey("/v2/invoices"))
                        .body("paths", hasKey("/v2/holds"));
    }

    @Test
    void metricsExposeHttpRequests() {
        // uma chamada de negócio antes: gera amostra em http_server_requests
        // (endpoints operacionais como /q/health não entram na métrica).
        given().contentType("application/json")
                        .body("{\"name\":\"metricas " + java.util.UUID.randomUUID() + "\"}")
                        .when().post("/v2/tenants");

        given().when().get("/q/metrics")
                        .then().statusCode(HttpStatus.SC_OK)
                        .body(containsString("http_server_requests"));
    }
}
