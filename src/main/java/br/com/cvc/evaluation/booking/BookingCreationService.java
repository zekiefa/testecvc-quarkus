package br.com.cvc.evaluation.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import br.com.cvc.evaluation.booking.dto.CreateBookingRequest;
import br.com.cvc.evaluation.catalog.BrokerCatalog;
import br.com.cvc.evaluation.inventory.InventoryService;
import br.com.cvc.evaluation.exceptions.BookingPeriodInvalidException;
import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;
import br.com.cvc.evaluation.exceptions.IdempotencyConflictException;
import br.com.cvc.evaluation.exceptions.InvalidRequestException;
import br.com.cvc.evaluation.catalog.QuotedNight;
import br.com.cvc.evaluation.pricing.PricingCalculator;
import br.com.cvc.evaluation.service.provider.BookingSettings;
import jakarta.transaction.Transactional;
import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.narayana.jta.QuarkusTransaction;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso de criação da reserva (docs/arquitetura.md §3.6).
 *
 * <p>A tarifa é lida do broker no momento da criação e congelada no snapshot; o broker
 * nunca é consultado de novo para uma reserva já criada (ADR-002).</p>
 *
 * <p>Idempotência: a chave identifica a intenção. Replay com a mesma chave e o mesmo dono
 * devolve a reserva existente; mesma chave com outro dono é conflito — devolver a reserva
 * alheia vazaria dados de terceiros. A corrida entre duas requisições simultâneas é
 * tratada no M1.6.</p>
 */
@ApplicationScoped
public class BookingCreationService {
    private static final Logger log = LoggerFactory.getLogger(BookingCreationService.class);

    private final BookingRepository repository;
    private final BrokerCatalog catalog;
    private final InventoryService inventory;
    private final BookingSettings settings;

    public BookingCreationService(final BookingRepository repository,
                    final BrokerCatalog catalog,
                    final InventoryService inventory,
                    final BookingSettings settings) {
        this.repository = repository;
        this.catalog = catalog;
        this.inventory = inventory;
        this.settings = settings;
    }

    public record CreationResult(Booking booking, boolean created) {
    }

    /**
     * Cria a reserva ou devolve a existente.
     *
     * <p>Quando {@code apiClientId} é informado (modo bedbank B2B, ADR-005), o estoque é
     * bloqueado no broker via hold/confirm em vez do inventário local. O hold expira sozinho
     * se a confirmação falhar.</p>
     *
     * <p>A transação é programática porque a perdedora da corrida precisa de uma transação
     * <b>nova</b> para reler: a violação da constraint única inutiliza a transação corrente.</p>
     */
    public CreationResult create(final CreateBookingRequest request, final String idempotencyKey,
                    final String subject, final java.util.UUID apiClientId) {
        return this.create(request, idempotencyKey, subject, apiClientId, null);
    }

    /**
     * Cria a reserva reusando um hold já criado no broker (fluxo hold → confirm do contrato v2).
     *
     * <p>Sem {@code existingHoldId}, o hold é criado aqui; com ele, o broker já alocou o
     * estoque e este método só confirma e replica a reserva no domínio.</p>
     */
    public CreationResult create(final CreateBookingRequest request, final String idempotencyKey,
                    final String subject, final java.util.UUID apiClientId, final java.util.UUID existingHoldId) {
        try {
            return QuarkusTransaction.requiringNew().call(() -> this.createOnce(request, idempotencyKey, subject,
                            apiClientId, existingHoldId));
        } catch (final RuntimeException failure) {
            final var winner = QuarkusTransaction.requiringNew()
                            .call(() -> this.repository.findByIdempotencyKey(idempotencyKey));
            if (winner.isPresent()) {
                log.info("Concurrent creation for key {}; replaying the winner", idempotencyKey);
                return this.replay(winner.get(), subject);
            }
            throw failure;
        }
    }

    private CreationResult createOnce(final CreateBookingRequest request, final String idempotencyKey,
                    final String subject, final java.util.UUID apiClientId, final java.util.UUID existingHoldId) {
        final var existing = this.repository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return this.replay(existing.get(), subject);
        }

        final var nights = this.validatePeriod(request.checkIn(), request.checkOut());
        final var quotedNights = this.catalog.quote(request.hotelId(), request.roomId(), request.ratePlanId(),
                        request.checkIn(), request.checkOut(), request.adults(), request.children(), nights);
        final var priced = price(quotedNights, request);

        // Modo bedbank: bloqueia estoque no broker antes de criar a reserva.
        UUID holdId = existingHoldId;
        // apiClientId (broker) e tenantId (nosso) são a mesma agência e o mesmo tipo (UUID).
        final UUID tenantId = apiClientId;
        if (apiClientId != null && holdId == null) {
            final var hold = this.catalog.hold(apiClientId, request.hotelId(), request.roomId(),
                            request.ratePlanId(), request.checkIn(), request.checkOut(), 1);
            holdId = hold.holdId();
        }

        final var booking = Booking.create(idempotencyKey,
                        subject,
                        request.hotelId(),
                        request.roomId(),
                        request.checkIn(),
                        request.checkOut(),
                        request.adults(),
                        request.children(),
                        this.settings.currency(),
                        priced.totalAmount(),
                        priced.commissionAmount(),
                        this.settings.currency(),
                        holdId,
                        tenantId,
                        new ArrayList<>(priced.breakdown()));

        // Modo legado: segura as noites no inventário local.
        if (apiClientId == null) {
            this.inventory.reserve(request.hotelId(), request.roomId(), request.checkIn(), request.checkOut());
        }

        this.repository.persist(booking);
        BookingEvent.of(booking, "CREATED", Map.of("idempotencyKey", idempotencyKey, "subject", subject)).persist();
        this.repository.flush();

        // Modo bedbank: confirma o hold depois que a reserva está gravada.
        // Se falhar, o hold expira sozinho (TTL) e libera o estoque.
        if (apiClientId != null) {
            this.catalog.confirmHold(holdId);
        }

        log.info("Booking created: {} (hotel {}, room {}, {} nights, holdId={})", booking.id, booking.hotelId,
                        booking.roomId, nights, holdId);
        return new CreationResult(booking, true);
    }

    private CreationResult replay(final Booking booking, final String subject) {
        if (!Objects.equals(booking.userSubject, subject)) {
            throw new IdempotencyConflictException("Idempotency-Key already used by another user");
        }
        log.info("Idempotent replay for key {} -> booking {}", booking.idempotencyKey, booking.id);
        return new CreationResult(booking, false);
    }

    private long validatePeriod(final LocalDate checkIn, final LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new BookingPeriodInvalidException("Checkout must be after checkin");
        }
        final var nights = checkIn.until(checkOut, ChronoUnit.DAYS);
        if (nights > this.settings.maxNights()) {
            throw new InvalidRequestException("Period must not exceed " + this.settings.maxNights() + " nights: " + nights);
        }
        return nights;
    }

    /**
     * Monta o detalhamento com a tarifa líquida (sem taxa ao hóspede) e calcula a comissão
     * devida ao hotel/agência sobre o total líquido.
     *
     * <p>Cada noite tem seu próprio preço líquido (o broker publica por data). O total ao
     * hóspede é a soma das noites — invariante do ADR-004. A comissão (ADR-005) é
     * total × commission-bps / 10.000, arredondada uma vez no fim.</p>
     */
    private PricedBooking price(final List<QuotedNight> nights, final CreateBookingRequest request) {
        final var breakdown = new ArrayList<NightlyRate>(nights.size());
        var total = BigDecimal.ZERO;

        for (final var night : nights) {
            // Sem taxa ao hóspede: preço = tarifa líquida do broker (ADR-005).
            final var adult = night.adult();
            final var child = night.child();
            breakdown.add(new NightlyRate(night.date().toString(), adult, child));
            total = total.add(PricingCalculator.nightlyTotal(adult, child, request.adults(), request.children()));
        }

        final var totalRounded = total.setScale(2, RoundingMode.HALF_UP);
        final var commission = totalRounded
                        .multiply(BigDecimal.valueOf(this.settings.commissionBps()))
                        .divide(BigDecimal.valueOf(10_000), RoundingMode.HALF_UP);

        return new PricedBooking(totalRounded, commission, List.copyOf(breakdown));
    }

    private record PricedBooking(BigDecimal totalAmount, BigDecimal commissionAmount,
                    List<NightlyRate> breakdown) {
    }

    /**
     * Cancela uma reserva por agência (ADR-005 / CDC art. 49).
     *
     * <p>Regras:</p>
     * <ul>
     *   <li>Somente reservas CONFIRMED podem ser canceladas.</li>
     *   <li>Depois do check-in (CHECKED_IN) não pode cancelar → 409.</li>
     *   <li>Reserva já cancelada/no-show/check-out → 409.</li>
     *   <li>Dentro da janela de arrependimento (7 dias da criação): reembolso total da comissão.</li>
     *   <li>Fora da janela: reembolso proporcional às noites não usadas.</li>
     *   <li>Se houver hold ativo no broker, ele expira (não confirmamos, deixa expirar pelo TTL).</li>
     * </ul>
     */
    @Transactional
    public Booking cancelAgencyBooking(final UUID bookingId, final UUID tenantId) {
        final var booking = this.repository.findById(bookingId);
        if (booking == null) {
            throw new InvalidRequestException("Reserva não encontrada: " + bookingId);
        }

        if (!Objects.equals(tenantId, booking.tenantId)) {
            throw new InvalidRequestException("Reserva não pertence a esta agência");
        }

        if (booking.status == BookingStatus.CANCELLED || booking.status == BookingStatus.NO_SHOW
                        || booking.status == BookingStatus.CHECKED_OUT) {
            throw new InvalidRequestException("Reserva não pode ser cancelada no estado atual: " + booking.status);
        }
        if (booking.status == BookingStatus.CHECKED_IN) {
            throw new InvalidRequestException("Não pode cancelar reserva após check-in");
        }

        // Calcula reembolso proporcional da comissão
        final var now = Instant.now();
        final var createdAt = booking.createdAt;
        final var totalNights = booking.checkIn.until(booking.checkOut, ChronoUnit.DAYS);
        final var commissionAmount = booking.commissionAmount != null ? booking.commissionAmount : BigDecimal.ZERO;

        BigDecimal refundAmount;
        if (now.isBefore(createdAt.plus(Duration.ofDays(this.settings.refundWindowDays())))) {
            // Janela de arrependimento (7 dias): reembolso total
            refundAmount = commissionAmount;
        } else {
            // Fora da janela: proporcional às noites não usadas
            final var today = LocalDate.now();
            final var nightsUsed = Math.max(0, today.compareTo(booking.checkIn) > 0
                            ? today.until(booking.checkOut, ChronoUnit.DAYS)
                            : 0);
            final var nightsNotUsed = Math.max(0, totalNights - nightsUsed);
            refundAmount = commissionAmount.multiply(BigDecimal.valueOf(nightsNotUsed))
                            .divide(BigDecimal.valueOf(totalNights), RoundingMode.HALF_UP);
        }

        booking.status = BookingStatus.CANCELLED;
        booking.refundAmountCents = refundAmount.intValue();
        booking.refundedAt = now;
        booking.refundReason = "cancelamento_agencia";

        this.repository.persist(booking);
        BookingEvent.of(booking, "CANCELLED", Map.of("bookingId", bookingId, "tenantId", tenantId,
                        "refundAmountCents", booking.refundAmountCents)).persist();
        this.repository.flush();

        log.info("Booking cancelled by agency: {} (tenant {}, refund {} cents)", bookingId, tenantId,
                        booking.refundAmountCents);
        return booking;
    }
}
