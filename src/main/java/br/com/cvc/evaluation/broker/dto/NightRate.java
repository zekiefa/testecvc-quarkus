package br.com.cvc.evaluation.broker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Tarifa líquida por noite no contrato v2 do broker.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NightRate(LocalDate date, BigDecimal adult, BigDecimal child) {
}
