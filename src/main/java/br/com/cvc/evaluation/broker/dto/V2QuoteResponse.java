package br.com.cvc.evaluation.broker.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Resposta de cotação no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2QuoteResponse(Long hotelId, Long roomTypeId, Long ratePlanId, LocalDate checkIn,
                    LocalDate checkOut, int adults, int children, String currency,
                    BigDecimal totalAmount, List<NightRate> nights, Instant updatedAt,
                    Instant staleAfter, String dataSource) {
}
