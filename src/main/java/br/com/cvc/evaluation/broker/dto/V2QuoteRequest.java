package br.com.cvc.evaluation.broker.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Requisição de cotação no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2QuoteRequest(Long hotelId, Long roomTypeId, Long ratePlanId, LocalDate checkIn,
                    LocalDate checkOut, int adults, int children) {
}
