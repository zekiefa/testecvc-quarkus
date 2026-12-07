package br.com.cvc.evaluation.broker;

import java.time.LocalDate;
import java.util.UUID;

import br.com.cvc.evaluation.broker.dto.BrokerHotelDetail;
import br.com.cvc.evaluation.broker.dto.BrokerQuote;
import br.com.cvc.evaluation.broker.dto.BrokerQuoteRequest;
import br.com.cvc.evaluation.broker.dto.BrokerSearchResponse;
import br.com.cvc.evaluation.broker.dto.AvailabilitySnapshot;
import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * Cliente do contrato v1/v2 do broker (repositório separado: testecvc-broker-quarkus).
 *
 * <p>O contrato v1 (cotacao, busca, detalhe) vive em /v1. O hold/confirm de estoque (ADR-005)
 * vive em /v2 e usa o mesmo cliente HTTP, só muda o prefixo de caminho.</p>
 */
@Path("/")
@RegisterRestClient(configKey = "broker-v1")
public interface BrokerQuoteClient {

    @POST
    @Path("v1/quotes")
    BrokerQuote quote(BrokerQuoteRequest request);

    /** Catálogo do hotel: quartos e regimes, sem preço (o preço vem da cotação). */
    @GET
    @Path("v1/hotels/{hotelId}")
    BrokerHotelDetail hotel(@PathParam("hotelId") long hotelId);

    /** Busca por destino: um item por hotel, com as noites do plano mais barato. */
    @GET
    @Path("v1/search")
    BrokerSearchResponse search(@QueryParam("cityCode") String cityCode,
                    @QueryParam("checkIn") LocalDate checkIn,
                    @QueryParam("checkOut") LocalDate checkOut,
                    @QueryParam("adults") int adults,
                    @QueryParam("children") int children);

    /** Estoque publicado do quarto no período (contrato v1). */
    @GET
    @Path("v1/availability")
    AvailabilitySnapshot availability(@QueryParam("roomTypeId") long roomTypeId,
                    @QueryParam("checkIn") LocalDate checkIn,
                    @QueryParam("checkOut") LocalDate checkOut);

    /** Bloqueia allotment por noite por um TTL (hold/confirm, ADR-005). */
    @POST
    @Path("v2/holds")
    HoldResponse hold(HoldRequest request);

    /** Converte um hold ativo em reserva firme (hold/confirm, ADR-005). */
    @POST
    @Path("v2/holds/{holdId}/confirm")
    void confirmHold(@PathParam("holdId") UUID holdId);
}
