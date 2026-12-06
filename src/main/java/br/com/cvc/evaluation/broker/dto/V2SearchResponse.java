package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/**
 * Resposta de busca de hotéis no contrato v2 do broker (agência).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2SearchResponse(String cityCode, LocalDate checkIn, LocalDate checkOut,
                    int adults, int children, List<V2SearchHit> items) {
}
