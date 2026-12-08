package br.com.cvc.evaluation.catalog;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;
import br.com.cvc.evaluation.exceptions.HotelNotFoundException;
import br.com.cvc.evaluation.exceptions.InvalidRequestException;
import br.com.cvc.evaluation.exceptions.RateUnavailableException;
import br.com.cvc.evaluation.extensions.WireMockExtensions;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Cobre os branches de erro dos métodos search, hotelDetail e quote do BrokerCatalog.
 */
@QuarkusTest
@QuarkusTestResource(WireMockExtensions.class)
class BrokerCatalogBranchesTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    BrokerCatalog catalog;

    @AfterEach
    void reset() {
        WireMockExtensions.resetToBaseStubs();
    }

    @Test
    void searchShouldReturnEmptyForNullItems() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v1/search"))
                        .willReturn(aResponse().withStatus(200)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody("{\"cityCode\":\"serra-negra\",\"checkIn\":\"2027-04-10\","
                                                        + "\"checkOut\":\"2027-04-13\",\"adults\":1,\"children\":0,"
                                                        + "\"hotels\":null}")));

        final var result = catalog.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0);

        assertEquals(List.of(), result);
    }

    @Test
    void searchShouldMap400ToInvalidRequest() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v1/search"))
                        .willReturn(aResponse().withStatus(400)));

        assertThrows(InvalidRequestException.class,
                        () -> catalog.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0));
    }

    @Test
    void searchShouldMap503ToUnavailable() {
        WireMockExtensions.server().stubFor(get(urlPathEqualTo("/v1/search"))
                        .willReturn(aResponse().withStatus(503)));

        assertThrows(BrokerUnavailableException.class,
                        () -> catalog.search("serra-negra", CHECK_IN, CHECK_OUT, 1, 0));
    }

    @Test
    void hotelDetailShouldMap404ToNotFound() {
        WireMockExtensions.server().stubFor(get(urlPathMatching("/v1/hotels/[0-9]+"))
                        .willReturn(aResponse().withStatus(404)));

        assertThrows(HotelNotFoundException.class, () -> catalog.hotelDetail(1));
    }

    @Test
    void hotelDetailShouldMapOtherErrorsToUnavailable() {
        WireMockExtensions.server().stubFor(get(urlPathMatching("/v1/hotels/[0-9]+"))
                        .willReturn(aResponse().withStatus(500)));

        assertThrows(BrokerUnavailableException.class, () -> catalog.hotelDetail(1));
    }

    @Test
    void quoteShouldMap404ToNotFound() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v1/quotes"))
                        .willReturn(aResponse().withStatus(404)));

        assertThrows(HotelNotFoundException.class,
                        () -> catalog.quote(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 0, 3));
    }

    @Test
    void quoteShouldMap409ToRateUnavailable() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v1/quotes"))
                        .willReturn(aResponse().withStatus(409)));

        assertThrows(RateUnavailableException.class,
                        () -> catalog.quote(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 0, 3));
    }

    @Test
    void quoteShouldMapOtherErrorsToUnavailable() {
        WireMockExtensions.server().stubFor(post(urlEqualTo("/v1/quotes"))
                        .willReturn(aResponse().withStatus(500)));

        assertThrows(BrokerUnavailableException.class,
                        () -> catalog.quote(1, 1, 1, CHECK_IN, CHECK_OUT, 1, 0, 3));
    }
}
