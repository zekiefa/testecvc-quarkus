package br.com.cvc.evaluation.extensions;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

public class WireMockExtensions implements QuarkusTestResourceLifecycleManager {

    private static WireMockServer wireMockServer;

    /** Exposto para testes que precisam adicionar stubs de erro. */
    public static WireMockServer server() {
        return wireMockServer;
    }

    /** Limpa todos os stubs e recria os base (para testes que adicionam stubs de erro). */
    public static void resetToBaseStubs() {
        if (wireMockServer == null) {
            return;
        }
        wireMockServer.resetAll();
        wireMockServer.stubFor(post(urlEqualTo("/v1/quotes"))
                        .willReturn(aResponse().withTransformers("broker-quote")));
        wireMockServer.stubFor(get(urlPathEqualTo("/v1/search"))
                        .willReturn(aResponse().withTransformers("broker-search")));
        wireMockServer.stubFor(get(urlPathMatching("/v1/hotels/[0-9]+"))
                        .willReturn(aResponse().withTransformers("broker-hotel-detail")));
        wireMockServer.stubFor(post(urlEqualTo("/v2/holds"))
                        .willReturn(okJson("{\"holdId\":\"b6f5462e-ef49-4a23-863f-458125e8a53d\","
                                        + "\"expiresAt\":\"2027-04-13T12:00:00Z\",\"nightsCount\":3}")));
        wireMockServer.stubFor(post(urlPathMatching("/v2/holds/[^/]+/confirm"))
                        .willReturn(okJson("{\"holdId\":\"b6f5462e-ef49-4a23-863f-458125e8a53d\","
                                        + "\"status\":\"CONFIRMED\"}")));
        stubV2EndpointsStatic();
        stubAvailabilityV1();
    }

    @Override
    public Map<String, String> start() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options()
                        .extensions(new BrokerQuoteStub(), new BrokerSearchStub(), new BrokerHotelDetailStub()));
        wireMockServer.start();

        stubQuoteV1();
        stubSearchV1();
        stubHotelDetailV1();
        stubHoldV2();
        stubV2EndpointsStatic();
        stubAvailabilityV1();

        return Map.of(
                        "quarkus.rest-client.\"broker-v1\".url", wireMockServer.baseUrl(),
                        "quarkus.rest-client.\"broker-v2\".url", wireMockServer.baseUrl());
    }

    @Override
    public void stop() {
        // Pode ser chamado duas vezes (reinício do Quarkus entre classes de teste):
        // parar um server já parado lança IllegalStateException.
        if (null != wireMockServer && wireMockServer.isRunning()) {
            wireMockServer.stop();
        }
    }

    /** Cotacao do contrato v1: o corpo e montado a partir da requisicao (ver BrokerQuoteStub). */
    private void stubQuoteV1() {
        wireMockServer.stubFor(post(urlEqualTo("/v1/quotes"))
                        .willReturn(aResponse().withTransformers("broker-quote")));
    }

    /** Busca do contrato v1: corpo montado a partir dos parametros da requisicao. */
    /** Detalhe do hotel no contrato v1. */
    private void stubHotelDetailV1() {
        wireMockServer.stubFor(get(urlPathMatching("/v1/hotels/[0-9]+"))
                        .willReturn(aResponse().withTransformers("broker-hotel-detail")));
    }

    /** Hold/confirm do contrato v2 (ADR-005): respostas fixas. */
    private void stubHoldV2() {
        wireMockServer.stubFor(post(urlEqualTo("/v2/holds"))
                        .willReturn(okJson("{\"holdId\":\"b6f5462e-ef49-4a23-863f-458125e8a53d\","
                                        + "\"expiresAt\":\"2027-04-13T12:00:00Z\",\"nightsCount\":3}")));
        wireMockServer.stubFor(post(urlPathMatching("/v2/holds/[^/]+/confirm"))
                        .willReturn(okJson("{\"holdId\":\"b6f5462e-ef49-4a23-863f-458125e8a53d\","
                                        + "\"status\":\"CONFIRMED\"}")));
    }

    /** Estoque v1 (M5.8): três noites com allotment 1. */
    private static void stubAvailabilityV1() {
        server().stubFor(get(urlPathEqualTo("/v1/availability"))
                        .willReturn(okJson("{\"roomTypeId\":1,\"checkIn\":\"2027-04-10\","
                                        + "\"checkOut\":\"2027-04-13\",\"minAllotment\":1,"
                                        + "\"nights\":[{\"date\":\"2027-04-10\",\"allotment\":1,\"stopSell\":false},"
                                        + "{\"date\":\"2027-04-11\",\"allotment\":1,\"stopSell\":false},"
                                        + "{\"date\":\"2027-04-12\",\"allotment\":1,\"stopSell\":false}],"
                                        + "\"updatedAt\":\"2027-04-10T12:00:00Z\","
                                        + "\"staleAfter\":\"2027-04-10T12:15:00Z\",\"dataSource\":\"SEED\"}")));
    }

    /** Stubs v2 (estático, para o reset). */
    private static void stubV2EndpointsStatic() {
        server().stubFor(get(urlPathEqualTo("/v2/search"))
                        .willReturn(okJson("{\"cityCode\":\"serra-negra\",\"checkIn\":\"2027-04-10\","
                                        + "\"checkOut\":\"2027-04-13\",\"adults\":1,\"children\":0,"
                                        + "\"items\":[]}")));
        server().stubFor(post(urlEqualTo("/v2/quotes"))
                        .willReturn(okJson("{\"hotelId\":1,\"roomId\":1,\"ratePlanId\":1,"
                                        + "\"checkIn\":\"2027-04-10\",\"checkOut\":\"2027-04-13\","
                                        + "\"adults\":1,\"children\":0,\"currency\":\"BRL\","
                                        + "\"totalAmount\":4050.00,\"nights\":[],"
                                        + "\"quotedAt\":\"2027-04-10T12:00:00Z\","
                                        + "\"expiresAt\":\"2027-04-13T12:00:00Z\",\"dataSource\":\"SEED\"}")));
        server().stubFor(get(urlPathEqualTo("/v2/bookings"))
                        .willReturn(okJson("[]")));
        server().stubFor(get(urlPathEqualTo("/v2/holds"))
                        .willReturn(okJson("[]")));
        server().stubFor(get(urlPathEqualTo("/v2/invoices"))
                        .willReturn(okJson("[]")));
    }

    private void stubSearchV1() {
        wireMockServer.stubFor(get(urlPathEqualTo("/v1/search"))
                        .willReturn(aResponse().withTransformers("broker-search")));
    }

}
