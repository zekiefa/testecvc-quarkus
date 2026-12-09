package br.com.cvc.evaluation.endpoint;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import br.com.cvc.evaluation.broker.BrokerV2Service;
import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import br.com.cvc.evaluation.broker.dto.V2HoldConfirmResponse;
import br.com.cvc.evaluation.broker.dto.V2QuoteRequest;
import br.com.cvc.evaluation.broker.dto.V2QuoteResponse;
import br.com.cvc.evaluation.broker.dto.V2SearchResponse;
import br.com.cvc.evaluation.booking.BookingCreationService;
import br.com.cvc.evaluation.booking.dto.BookingResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * Endpoints v2 para agências (bedbank B2B).
 *
 * <p>Autenticação por {@code X-Api-Key} via {@link TenantAuthFilter} (caminhos {@code /v2/*}).
 * Cada endpoint delega para o {@link BrokerV2Service}, que por sua vez chama o broker v2.</p>
 */
@Path("/v2")
@Produces(MediaType.APPLICATION_JSON)
public class V2BookingEndpoint {

    private final BrokerV2Service service;
    private final BookingCreationService bookingService;
    private final br.com.cvc.evaluation.agency.InvoiceService invoiceService;
    private final br.com.cvc.evaluation.web.TenantContext tenantContext;
    private final br.com.cvc.evaluation.booking.BookingRepository bookingRepository;

    public V2BookingEndpoint(final BrokerV2Service service, final BookingCreationService bookingService,
                    final br.com.cvc.evaluation.agency.InvoiceService invoiceService,
                    final br.com.cvc.evaluation.web.TenantContext tenantContext,
                    final br.com.cvc.evaluation.booking.BookingRepository bookingRepository) {
        this.service = service;
        this.bookingService = bookingService;
        this.invoiceService = invoiceService;
        this.tenantContext = tenantContext;
        this.bookingRepository = bookingRepository;
    }

    @GET
    @Path("/search")
    public V2SearchResponse search(@QueryParam("cityCode") final String cityCode,
                    @QueryParam("checkIn") final LocalDate checkIn,
                    @QueryParam("checkOut") final LocalDate checkOut,
                    @QueryParam("adults") final int adults,
                    @QueryParam("children") final int children,
                    @QueryParam("limit") final Integer limit,
                    @QueryParam("offset") final Integer offset) {
        return this.service.search(cityCode, checkIn, checkOut, adults, children, limit, offset);
    }

    @POST
    @Path("/quotes")
    public V2QuoteResponse quote(final V2QuoteRequest request) {
        return this.service.quote(request);
    }

    @POST
    @Path("/holds")
    public HoldResponse hold(final HoldRequest request) {
        return this.service.hold(request);
    }

    /**
     * Confirma o hold no broker e replica a reserva no nosso domínio.
     *
     * <p>O corpo é o mesmo {@link HoldRequest} do {@code POST /v2/holds}: precisa dos
     * hóspedes e do hotel para precificar e gravar o {@code Booking}. Sem corpo, só
     * confirma no broker (comportamento antigo, mantido por compatibilidade).</p>
     */
    @POST
    @Path("/holds/{holdId}/confirm")
    public V2HoldConfirmResponse confirmHold(@PathParam("holdId") final UUID holdId,
                    final HoldRequest request) {
        if (request == null || request.hotelId() == null) {
            this.service.confirmHold(holdId);
            return new V2HoldConfirmResponse(holdId, "CONFIRMED");
        }
        final var tenant = this.tenantContext.require();
        final var bookingRequest = new br.com.cvc.evaluation.booking.dto.CreateBookingRequest(
                        request.hotelId().intValue(), (int) request.roomTypeId(),
                        (int) request.ratePlanId(), request.checkIn(), request.checkOut(),
                        request.adults() == null ? 1 : request.adults(),
                        request.children() == null ? 0 : request.children());
        this.bookingService.create(bookingRequest, "hold:" + holdId, tenant.id.toString(),
                        tenant.id, holdId);
        return new V2HoldConfirmResponse(holdId, "CONFIRMED");
    }

    /**
     * Reservas da agência autenticada, do nosso domínio (preço, comissão, reembolso,
     * status nosso). O holdId do broker não é exposto: é detalhe interno.
     */
    @GET
    @Path("/bookings")
    public java.util.List<br.com.cvc.evaluation.booking.dto.BookingResponse> listBookings(
                    @QueryParam("checkIn") final LocalDate checkIn,
                    @QueryParam("checkOut") final LocalDate checkOut,
                    @QueryParam("status") final br.com.cvc.evaluation.booking.BookingStatus status) {
        final var tenant = this.tenantContext.require();
        return this.bookingRepository.findByTenant(tenant.id, checkIn, checkOut, status).stream()
                        .map(br.com.cvc.evaluation.booking.dto.BookingResponse::from)
                        .toList();
    }


    /**
     * Faturas da agência autenticada. Lê do nosso {@link InvoiceService}; o broker não
     * emite faturas.
     */
    @GET
    @Path("/invoices")
    public java.util.List<br.com.cvc.evaluation.agency.InvoiceResponse> listInvoices(
                    @QueryParam("month") final String month) {
        final var tenant = this.tenantContext.require();
        return this.invoiceService.listByTenant(tenant.id, month).stream()
                        .map(br.com.cvc.evaluation.agency.InvoiceResponse::from)
                        .toList();
    }

    @DELETE
    @Path("/bookings/{id}/cancel")
    public BookingResponse cancel(@PathParam("id") final UUID bookingId,
                    @QueryParam("tenantId") final UUID tenantId) {
        final var cancelled = this.bookingService.cancelAgencyBooking(bookingId, tenantId);
        return BookingResponse.from(cancelled);
    }
}
