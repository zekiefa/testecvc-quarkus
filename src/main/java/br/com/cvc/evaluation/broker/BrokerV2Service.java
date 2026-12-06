package br.com.cvc.evaluation.broker;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import br.com.cvc.evaluation.broker.dto.HoldRequest;
import br.com.cvc.evaluation.broker.dto.HoldResponse;
import br.com.cvc.evaluation.broker.dto.V2Booking;
import br.com.cvc.evaluation.broker.dto.V2HoldConfirmResponse;
import br.com.cvc.evaluation.broker.dto.V2Invoice;
import br.com.cvc.evaluation.broker.dto.V2QuoteRequest;
import br.com.cvc.evaluation.broker.dto.V2QuoteResponse;
import br.com.cvc.evaluation.broker.dto.V2SearchResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Serviço de bedbank B2B: expõe o contrato v2 para agências.
 *
 * <p>Delegada para o broker v2 via {@code BrokerV2Client}, traduzindo falhas de transporte
 * em respostas do nosso domínio.</p>
 */
@ApplicationScoped
public class BrokerV2Service {

    private static final Logger log = LoggerFactory.getLogger(BrokerV2Service.class);

    private final BrokerV2Client client;

    public BrokerV2Service(@RestClient final BrokerV2Client client) {
        this.client = client;
    }

    public V2SearchResponse search(final String cityCode, final LocalDate checkIn,
                    final LocalDate checkOut, final int adults, final int children,
                    final Integer limit, final Integer offset) {
        try {
            return this.client.search(cityCode, checkIn, checkOut, adults, children, limit, offset);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    public V2QuoteResponse quote(final V2QuoteRequest request) {
        try {
            return this.client.quote(request);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    public HoldResponse hold(final HoldRequest request) {
        try {
            return this.client.hold(request);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    public V2HoldConfirmResponse confirmHold(final UUID holdId) {
        try {
            return this.client.confirmHold(holdId);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    public List<V2Booking> listBookings(final LocalDate checkIn, final LocalDate checkOut,
                    final Integer limit, final Integer offset) {
        try {
            return this.client.listBookings(checkIn, checkOut, limit, offset);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    public List<V2Invoice> listInvoices(final String month, final Integer limit,
                    final Integer offset) {
        try {
            return this.client.listInvoices(month, limit, offset);
        } catch (final WebApplicationException e) {
            throw toDomainException(e);
        }
    }

    private WebApplicationException toDomainException(final WebApplicationException e) {
        if (e.getResponse() == null) {
            return new WebApplicationException(
                            jakarta.ws.rs.core.Response.status(
                                            jakarta.ws.rs.core.Response.Status.SERVICE_UNAVAILABLE)
                                            .entity("{\"type\":\"broker-unavailable\",\"detail\":\"Broker unreachable\"}")
                                            .build());
        }
        return e;
    }
}
