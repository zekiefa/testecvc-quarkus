package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Reserva firme no contrato v2 do broker: hold confirmado agrupado por holdId.
 * O broker não guarda preço nem comissão (isso é do serviço de reservas).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2Booking(UUID holdId, long roomTypeId, long ratePlanId, LocalDate checkIn,
                    LocalDate checkOut, int nights, int allotmentPerNight, Instant confirmedAt) {
}
