package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Resposta de confirmação de hold no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2HoldConfirmResponse(UUID holdId, String status) {
}
