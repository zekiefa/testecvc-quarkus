package br.com.cvc.evaluation.inventory;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * M5.8 — reconciliação broker × espelho local: detecta divergência e nunca escreve
 * no broker (o único stub adicional é de leitura).
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class StockReconciliationTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    StockReconciliationService service;

    @Inject
    InventoryService inventoryService;

    @Inject
    InventoryRepository repository;

    private int roomId;

    @BeforeEach
    void setup() {
        // roomId único: o banco é compartilhado entre classes de teste.
        roomId = Math.abs(java.util.concurrent.ThreadLocalRandom.current().nextInt());
        inventoryService.materialize(1, roomId, CHECK_IN, CHECK_OUT);
    }

    @AfterEach
    void reset() {
        WireMockExtensions.resetToBaseStubs();
    }

    @Test
    void matchingStockShouldHaveNoDivergence() {
        final var result = service.reconcile();

        org.junit.jupiter.api.Assertions.assertTrue(result.rooms() >= 1);
        org.junit.jupiter.api.Assertions.assertTrue(result.nights() >= 3);
        // sem divergência para a sala deste teste
        org.junit.jupiter.api.Assertions.assertTrue(result.divergences().stream()
                        .noneMatch(d -> d.roomId() == roomId));
    }

    @Test
    void differentBrokerStockShouldBeReported() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v1/availability"))
                        .willReturn(okJson("{\"roomTypeId\":1,\"checkIn\":\"2027-04-10\","
                                        + "\"checkOut\":\"2027-04-13\",\"minAllotment\":5,"
                                        + "\"nights\":[{\"date\":\"2027-04-10\",\"allotment\":5,\"stopSell\":false},"
                                        + "{\"date\":\"2027-04-11\",\"allotment\":5,\"stopSell\":false},"
                                        + "{\"date\":\"2027-04-12\",\"allotment\":5,\"stopSell\":false}],"
                                        + "\"updatedAt\":\"2027-04-10T12:00:00Z\","
                                        + "\"staleAfter\":\"2027-04-10T12:15:00Z\",\"dataSource\":\"SEED\"}")));

        final var result = service.reconcile();

        final var mine = result.divergences().stream()
                        .filter(d -> d.roomId() == roomId).toList();
        assertEquals(3, mine.size());
        mine.forEach(d -> {
            assertEquals(1, d.localAvailable());
            assertEquals(5, d.brokerAllotment());
        });
    }

    @Test
    void brokerFailureShouldNotAbortReconciliation() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v1/availability"))
                        .willReturn(aResponse().withStatus(500)));

        final var result = service.reconcile();

        // quarto pulado por indisponibilidade; a execução termina sem exceção
        org.junit.jupiter.api.Assertions.assertTrue(result.divergences().stream()
                        .noneMatch(d -> d.roomId() == roomId));
    }

    @Test
    void reconciliationShouldNeverWriteToBroker() {
        service.reconcile();

        final var posts = WireMockExtensions.server().findAll(
                        com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(
                                        com.github.tomakehurst.wiremock.client.WireMock.urlMatching("/.*")));
        assertEquals(0, posts.size());
    }
}
