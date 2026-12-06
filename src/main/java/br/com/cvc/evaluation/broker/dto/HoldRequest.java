package br.com.cvc.evaluation.broker.dto;

import java.time.LocalDate;

/**
 * Requisição de hold (bloqueio temporário de estoque) para o contrato v2 do broker.
 */
public record HoldRequest(long apiClientId, long roomTypeId, long ratePlanId,
                LocalDate checkIn, LocalDate checkOut, int allotmentPerNight) {
}
