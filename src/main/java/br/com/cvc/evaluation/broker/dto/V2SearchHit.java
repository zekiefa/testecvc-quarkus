package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/**
 * Um item de busca por hotel (plano mais barato do período).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record V2SearchHit(Long hotelId, String hotelName, String cityCode, String cityName,
                    Long roomTypeId, String roomTypeName, Long ratePlanId, String ratePlanName,
                    String board, String cancellationPolicy, BigDecimal totalAmount,
                    String currency, Instant updatedAt, Instant staleAfter, String dataSource,
                    List<NightRate> nights) {
}
