package br.com.cvc.evaluation.inventory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import br.com.cvc.evaluation.catalog.BrokerCatalog;
import br.com.cvc.evaluation.exceptions.BrokerUnavailableException;

/**
 * Reconciliação de estoque broker × espelho local (M5.8, ADR-002/005).
 *
 * <p>O broker é a fonte da verdade de estoque. Este serviço apenas <b>lê</b> o broker e
 * compara com o {@code room_inventory} local; divergência gera log de alerta. Nunca
 * envia escrita ao broker — o espelho não substitui o estoque publicado.</p>
 *
 * <p>O estoque é global (quarto × noite), não por agência: o que é por tenant são as
 * reservas/holds, cobertos pelo faturamento e pelo cancelamento.</p>
 */
@ApplicationScoped
public class StockReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(StockReconciliationService.class);

    /** Divergência de uma noite: o que o espelho local acha vs o que o broker publica. */
    public record Divergence(Integer hotelId, Integer roomId, LocalDate stayDate,
                    int localAvailable, int brokerAllotment) {
    }

    /** Resumo da execução. */
    public record Result(int rooms, int nights, List<Divergence> divergences) {
        public int divergenceCount() {
            return this.divergences.size();
        }
    }

    private final InventoryRepository repository;
    private final BrokerCatalog catalog;

    public StockReconciliationService(final InventoryRepository repository,
                    final BrokerCatalog catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    /**
     * Compara o espelho local com o broker. Erro de um quarto não interrompe os demais.
     */
    public Result reconcile() {
        final var rows = this.repository.findAllRows();
        final var divergences = new ArrayList<Divergence>();
        var rooms = 0;
        var nights = 0;

        var index = 0;
        while (index < rows.size()) {
            final var first = rows.get(index);
            final var group = new ArrayList<InventoryRepository.InventoryRow>();
            while (index < rows.size()
                            && rows.get(index).roomId().equals(first.roomId())
                            && rows.get(index).hotelId().equals(first.hotelId())) {
                group.add(rows.get(index));
                index++;
            }
            rooms++;

            final var checkIn = group.getFirst().stayDate();
            final var checkOut = group.getLast().stayDate().plusDays(1);
            final br.com.cvc.evaluation.broker.dto.AvailabilitySnapshot snapshot;
            try {
                snapshot = this.catalog.availability(first.roomId(), checkIn, checkOut);
            } catch (final BrokerUnavailableException e) {
                log.warn("Stock reconciliation skipped room {}: {}", first.roomId(), e.getMessage());
                continue;
            }
            if (snapshot == null || snapshot.nights() == null) {
                log.warn("Stock reconciliation: broker returned no availability for room {}",
                                first.roomId());
                continue;
            }

            final var byDate = new java.util.HashMap<LocalDate, Integer>();
            for (final var night : snapshot.nights()) {
                byDate.put(night.date(), night.allotment());
            }
            for (final var row : group) {
                nights++;
                final var brokerAllotment = byDate.getOrDefault(row.stayDate(), 0);
                if (row.available() != brokerAllotment) {
                    divergences.add(new Divergence(row.hotelId(), row.roomId(), row.stayDate(),
                                    row.available(), brokerAllotment));
                }
            }
        }

        divergences.forEach(d -> log.warn(
                        "Stock divergence: hotel {} room {} night {} local={} broker={}",
                        d.hotelId(), d.roomId(), d.stayDate(), d.localAvailable(), d.brokerAllotment()));
        log.info("Stock reconciliation: {} rooms, {} nights, {} divergences",
                        rooms, nights, divergences.size());
        return new Result(rooms, nights, divergences);
    }
}
