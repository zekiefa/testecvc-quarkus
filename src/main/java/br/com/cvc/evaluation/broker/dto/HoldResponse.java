package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Resposta de criação de um hold do contrato v2 do broker.
 */
public record HoldResponse(UUID holdId, Instant expiresAt, int nightsCount) {
}
