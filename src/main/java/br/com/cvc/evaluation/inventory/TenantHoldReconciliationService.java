package br.com.cvc.evaluation.inventory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import br.com.cvc.evaluation.agency.Tenant;
import br.com.cvc.evaluation.agency.TenantRepository;
import br.com.cvc.evaluation.booking.Booking;
import br.com.cvc.evaluation.booking.BookingRepository;
import br.com.cvc.evaluation.booking.BookingStatus;
import br.com.cvc.evaluation.broker.BrokerV2Service;

/**
 * Reconciliação por agência (M5.9): compara os holds do broker com as reservas
 * confirmadas com {@code holdId} do nosso lado.
 *
 * <p>Detecta duas divergências: hold ativo no broker sem reserva correspondente, e
 * reserva confirmada com holdId sem hold no broker. Só leitura — nunca escreve no broker.</p>
 */
@ApplicationScoped
public class TenantHoldReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(TenantHoldReconciliationService.class);

    public record Divergence(UUID tenantId, UUID holdId, String kind) {
        public static final String HOLD_WITHOUT_BOOKING = "hold_sem_reserva";
        public static final String BOOKING_WITHOUT_HOLD = "reserva_sem_hold";
    }

    public record Result(int tenants, List<Divergence> divergences) {
        public int divergenceCount() {
            return this.divergences.size();
        }
    }

    private final TenantRepository tenants;
    private final BookingRepository bookings;
    private final BrokerV2Service broker;
    private final int windowDays;

    public TenantHoldReconciliationService(final TenantRepository tenants,
                    final BookingRepository bookings, final BrokerV2Service broker,
                    @ConfigProperty(name = "stock.reconciliation.window-days", defaultValue = "30") final int windowDays) {
        this.tenants = tenants;
        this.bookings = bookings;
        this.broker = broker;
        this.windowDays = windowDays;
    }

    public Result reconcile() {
        final var from = LocalDate.now().minusDays(this.windowDays);
        final var to = LocalDate.now().plusDays(this.windowDays);
        final var active = this.tenants.find("status = ?1", Tenant.Status.ACTIVE).list();
        final var divergences = new ArrayList<Divergence>();

        for (final var tenant : active) {
            final List<br.com.cvc.evaluation.broker.dto.V2HoldView> holds;
            try {
                holds = this.broker.listHolds(tenant.id, from, to);
            } catch (final RuntimeException e) {
                // Broker indisponível (ou fora do contrato) não derruba a reconciliação.
                log.warn("Tenant reconciliation skipped tenant {}: {}", tenant.id, e.getMessage());
                continue;
            }

            final Map<UUID, Boolean> brokerHolds = holds.stream()
                            .filter(h -> "ACTIVE".equals(h.status()))
                            .collect(Collectors.toMap(h -> h.holdId(), h -> Boolean.TRUE,
                                            (a, b) -> a));
            final var confirmed = this.bookings.find("tenantId = ?1 and status = ?2 and holdId is not null",
                            tenant.id, BookingStatus.CONFIRMED).<Booking>list();
            final var ourHolds = confirmed.stream()
                            .map(b -> b.holdId)
                            .collect(Collectors.toSet());

            brokerHolds.keySet().stream()
                            .filter(holdId -> !ourHolds.contains(holdId))
                            .forEach(holdId -> divergences
                                            .add(new Divergence(tenant.id, holdId,
                                                            Divergence.HOLD_WITHOUT_BOOKING)));
            ourHolds.stream()
                            .filter(holdId -> !brokerHolds.containsKey(holdId))
                            .forEach(holdId -> divergences
                                            .add(new Divergence(tenant.id, holdId,
                                                            Divergence.BOOKING_WITHOUT_HOLD)));
        }

        divergences.forEach(d -> log.warn(
                        "Tenant stock divergence: tenant {} hold {} kind {}",
                        d.tenantId(), d.holdId(), d.kind()));
        log.info("Tenant reconciliation: {} tenants, {} divergences",
                        active.size(), divergences.size());
        return new Result(active.size(), divergences);
    }
}
