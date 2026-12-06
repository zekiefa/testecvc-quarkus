package br.com.cvc.evaluation.catalog;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Cobre os caminhos de erro do BrokerCatalog.hold/confirmHold (ADR-005)
 * usando o WireMock para simular respostas de falha do broker.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class BrokerCatalogErrorTest {

    private static final java.util.UUID TENANT_ID = java.util.UUID.randomUUID();

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);
    private static final UUID HOLD_ID = UUID.fromString("b6f5462e-ef49-4a23-863f-458125e8a53d");

    @Inject
    BrokerCatalog catalog;

    @AfterEach
    void resetStubs() {
        WireMockExtensions.resetToBaseStubs();
    }

    @Test
    void holdShouldMapBrokerErrorToUnavailable() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v2/holds"))
                        .willReturn(aResponse().withStatus(500)));

        assertThrows(BrokerUnavailableException.class,
                        () -> catalog.hold(TENANT_ID, 1, 1, 1, CHECK_IN, CHECK_OUT, 2));
    }

    @Test
    void confirmHoldShouldMapBrokerNotFound() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v2/holds/" + HOLD_ID + "/confirm"))
                        .willReturn(aResponse().withStatus(404)));

        assertThrows(BrokerUnavailableException.class, () -> catalog.confirmHold(HOLD_ID));
    }

    @Test
    void confirmHoldShouldMapBrokerConflict() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v2/holds/" + HOLD_ID + "/confirm"))
                        .willReturn(aResponse().withStatus(409)));

        assertThrows(BrokerUnavailableException.class, () -> catalog.confirmHold(HOLD_ID));
    }
}
