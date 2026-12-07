package br.com.cvc.evaluation.booking;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;

@ApplicationScoped
public class BookingRepository implements PanacheRepositoryBase<Booking, UUID> {

    /** Usado pelo caso de uso de criação para responder de forma idempotente (ADR-003). */
    public Optional<Booking> findByIdempotencyKey(final String idempotencyKey) {
        return find("idempotencyKey", idempotencyKey).firstResultOptional();
    }

    public Optional<Booking> findBookingById(final UUID id) {
        return findByIdOptional(id);
    }

    /**
     * Reservas do tenant, com filtros opcionais de período (checkIn) e status.
     * Somente leitura: o endpoint v2 da agência.
     */
    public List<Booking> findByTenant(final UUID tenantId, final LocalDate checkIn,
                    final LocalDate checkOut, final BookingStatus status) {
        final var query = new StringBuilder("tenantId = ?1");
        final var params = new java.util.ArrayList<Object>();
        params.add(tenantId);
        if (checkIn != null) {
            query.append(" and checkIn >= ?").append(params.size() + 1);
            params.add(checkIn);
        }
        if (checkOut != null) {
            query.append(" and checkOut <= ?").append(params.size() + 1);
            params.add(checkOut);
        }
        if (status != null) {
            query.append(" and status = ?").append(params.size() + 1);
            params.add(status);
        }
        query.append(" order by checkIn desc");
        return find(query.toString(), params.toArray()).list();
    }

    public List<Booking> findByHotelAndRoom(final Integer hotelId, final Integer roomId) {
        return list("hotelId = ?1 and roomId = ?2 order by checkIn", hotelId, roomId);
    }

    /** Reservas ativas que terminam antes de uma data — base para a rotina de NO_SHOW (M2). */
    public List<Booking> findActiveEndingBefore(final LocalDate date) {
        return list("status in ?1 and checkOut < ?2",
                        List.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN), date);
    }
}
