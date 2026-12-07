package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Hold do broker para uma agência (contrato v2). Somente leitura.
 */
public record V2HoldView(UUID holdId, long roomTypeId, long ratePlanId, LocalDate stayDate,
                int allotment, Instant expiresAt, String status, Instant confirmedAt) {
}
