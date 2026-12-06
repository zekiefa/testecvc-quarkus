package br.com.cvc.evaluation.broker.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Reserva no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2Booking(UUID id, Long hotelId, Long roomId, LocalDate checkIn, LocalDate checkOut,
                    int adults, int children, String status, String currency,
                    BigDecimal totalAmount, BigDecimal commissionAmount,
                    String commissionCurrency, Instant createdAt) {
}
