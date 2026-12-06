package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Fatura no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2Invoice(UUID id, String month, int amountCents, String currency, String status,
                    LocalDate dueDate, Instant createdAt) {
}
