package br.com.cvc.evaluation.broker.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Disponibilidade publicada pelo broker para um quarto e período (contrato v1).
 * Noite não publicada vem com allotment 0 e stopSell.
 */
public record AvailabilitySnapshot(Long roomTypeId, LocalDate checkIn, LocalDate checkOut,
                int minAllotment, List<Night> nights, Instant updatedAt, Instant staleAfter,
                String dataSource) {

    public record Night(LocalDate date, int allotment, boolean stopSell) {
    }
}
