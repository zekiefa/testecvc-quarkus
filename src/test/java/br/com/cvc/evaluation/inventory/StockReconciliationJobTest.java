package br.com.cvc.evaluation.inventory;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * M5.8 — o job noturno chama a reconciliação sem lançar em caso de falha do broker.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class StockReconciliationJobTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    StockReconciliationJob job;

    @Inject
    InventoryService inventoryService;

    @Inject
    InventoryRepository repository;

    private int roomId;

    @BeforeEach
    void setup() {
        roomId = Math.abs(java.util.concurrent.ThreadLocalRandom.current().nextInt());
        inventoryService.materialize(1, roomId, CHECK_IN, CHECK_OUT);
    }

    @org.junit.jupiter.api.AfterEach
    void reset() {
        WireMockExtensions.resetToBaseStubs();
    }

    @Test
    void nightlyShouldRunWithoutFailing() {
        assertDoesNotThrow(() -> job.nightly());
    }

    @Test
    void nightlyShouldSurviveBrokerFailure() {
        WireMockExtensions.server().stubFor(
                        com.github.tomakehurst.wiremock.client.WireMock.get(
                                        com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo("/v1/availability"))
                                        .willReturn(com.github.tomakehurst.wiremock.client.WireMock
                                                        .aResponse().withStatus(500)));

        assertDoesNotThrow(() -> job.nightly());
    }
}
