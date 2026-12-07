package br.com.cvc.evaluation.broker;

import java.time.LocalDate;
import java.util.UUID;

import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import br.com.cvc.evaluation.broker.dto.V2Booking;
import br.com.cvc.evaluation.broker.dto.V2HoldConfirmResponse;
import br.com.cvc.evaluation.broker.dto.V2HoldView;
import br.com.cvc.evaluation.broker.dto.V2Invoice;
import br.com.cvc.evaluation.broker.dto.V2QuoteRequest;
import br.com.cvc.evaluation.broker.dto.V2QuoteResponse;
import br.com.cvc.evaluation.broker.dto.V2SearchResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * Cliente do contrato v2 do broker (bedbank B2B).
 *
 * <p>Endpoints para agências: busca, cotação, hold/confirm de estoque, listagem de
 * reservas e faturas. Autenticação por {@code X-Api-Key} tratada pelo
 * {@code TenantAuthFilter} no serviço de reservas; este cliente só faz a chamada HTTP.</p>
 */
@Path("/")
@RegisterRestClient(configKey = "broker-v2")
public interface BrokerV2Client {

    /** Busca hotéis por cidade com preço do período (contrato v2). */
    @GET
    @Path("v2/search")
    V2SearchResponse search(@QueryParam("cityCode") String cityCode,
                    @QueryParam("checkIn") LocalDate checkIn,
                    @QueryParam("checkOut") LocalDate checkOut,
                    @QueryParam("adults") int adults,
                    @QueryParam("children") int children,
                    @QueryParam("limit") Integer limit,
                    @QueryParam("offset") Integer offset);

    /** Cota uma estadia com tarifa líquida por noite (contrato v2). */
    @POST
    @Path("v2/quotes")
    V2QuoteResponse quote(V2QuoteRequest request);

    /** Bloqueia allotment por noite por um TTL (hold/confirm, contrato v2). */
    @POST
    @Path("v2/holds")
    HoldResponse hold(HoldRequest request);

    /** Converte um hold ativo em reserva firme (contrato v2). */
    @POST
    @Path("v2/holds/{holdId}/confirm")
    V2HoldConfirmResponse confirmHold(@PathParam("holdId") UUID holdId);

    /** Lista reservas da agência autenticada (contrato v2). */
    @GET
    @Path("v2/bookings")
    java.util.List<V2Booking> listBookings(@QueryParam("checkIn") LocalDate checkIn,
                    @QueryParam("checkOut") LocalDate checkOut,
                    @QueryParam("limit") Integer limit, @QueryParam("offset") Integer offset);

    /**
     * Lista os holds da agência (contrato v2). Com escopo admin, aceita consultar
     * outra agência por {@code apiClientId} — caminho da reconciliação.
     */
    @GET
    @Path("v2/holds")
    java.util.List<V2HoldView> listHolds(@QueryParam("apiClientId") UUID apiClientId,
                    @QueryParam("checkIn") LocalDate checkIn,
                    @QueryParam("checkOut") LocalDate checkOut,
                    @jakarta.ws.rs.HeaderParam("X-Api-Key") String apiKey);

    /** Lista faturas da agência autenticada (contrato v2). */
    @GET
    @Path("v2/invoices")
    java.util.List<V2Invoice> listInvoices(@QueryParam("month") String month,
                    @QueryParam("limit") Integer limit, @QueryParam("offset") Integer offset);
}
