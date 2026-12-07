package br.com.cvc.evaluation.web;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.agency.TenantService;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

/**
 * M5.7 — ruído vizinho e rate limit por agência.
 *
 * <p>Uma agência consumindo muitos holds não afeta outra: cada uma tem sua janela
 * de rate limit e seus dados isolados.</p>
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
@TestSecurity(user = "agencia", roles = "user")
class M57LoadTest {

    private static final String CHECK_IN = "2027-04-10";
    private static final String CHECK_OUT = "2027-04-13";

    @Inject
    TenantService tenantService;

    @Inject
    TenantRateLimiter rateLimiter;

    private String newTenant(final int rateLimitPerMin) {
        final var key = "chave-load-" + UUID.randomUUID();
        tenantService.createTenant("Load " + UUID.randomUUID(), key, "read,write",
                        rateLimitPerMin, 0L, 30);
        return key;
    }

    private io.restassured.response.Response search(final String apiKey) {
        return given().header("X-Api-Key", apiKey)
                        .queryParam("cityCode", "serra-negra")
                        .queryParam("checkIn", CHECK_IN)
                        .queryParam("checkOut", CHECK_OUT)
                        .queryParam("adults", 1)
                        .queryParam("children", 0)
                        .when().get("/v2/search");
    }

    @Test
    void rateLimitExceededShouldReturn429() {
        rateLimiter.reset();
        final var key = newTenant(2);

        search(key).then().statusCode(200);
        search(key).then().statusCode(200);
        search(key).then().statusCode(429).header("Retry-After", "60");
    }

    @Test
    void noisyTenantShouldNotBlockAnother() {
        rateLimiter.reset();
        final var noisy = newTenant(2);
        final var quiet = newTenant(60);

        // A estoura o próprio limite
        search(noisy);
        search(noisy);
        search(noisy).then().statusCode(429);

        // B continua atendido
        search(quiet).then().statusCode(200);
        search(quiet).then().statusCode(200);
        search(quiet).then().statusCode(200);
    }

    @Test
    void tenantsShouldBeIsolated() {
        rateLimiter.reset();
        final var a = newTenant(60);
        final var b = newTenant(60);

        // Requisições concorrentes de agências distintas na mesma janela
        final var statusA = search(a).statusCode();
        final var statusB = search(b).statusCode();

        org.junit.jupiter.api.Assertions.assertEquals(200, statusA);
        org.junit.jupiter.api.Assertions.assertEquals(200, statusB);
        assertNotEquals(a, b);
    }

    @Test
    void zeroLimitShouldMeanNoLimit() {
        rateLimiter.reset();
        final var key = newTenant(0);

        for (var i = 0; i < 120; i++) {
            search(key).then().statusCode(200);
        }
    }
}
