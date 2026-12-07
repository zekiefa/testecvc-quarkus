package br.com.cvc.evaluation.agency;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import br.com.cvc.evaluation.booking.Booking;

/**
 * Faturamento mensal por agência (ADR-005).
 *
 * <p>Gera fatura mensal a partir das comissões das reservas confirmadas do período.
 * Marca faturas vencidas quando a data de vencimento passou e o status ainda é OPEN.</p>
 */
@ApplicationScoped
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final TenantRepository tenantRepository;
    private final EntityManager entityManager;

    public InvoiceService(final InvoiceRepository invoiceRepository,
                    final TenantRepository tenantRepository, final EntityManager entityManager) {
        this.invoiceRepository = invoiceRepository;
        this.tenantRepository = tenantRepository;
        this.entityManager = entityManager;
    }

    /**
     * Gera (ou retorna) a fatura do mês para a agência.
     *
     * <p>Soma as comissões das reservas confirmadas no mês de referência. Se já existe
     * fatura para o mês, retorna a existente sem recriar.</p>
     */
    @Transactional
    public Invoice generateOrGet(final UUID tenantId, final String month) {
        final var existing = invoiceRepository.findByTenantAndMonth(tenantId, month);
        if (existing != null) {
            return existing;
        }

        final var tenant = tenantRepository.find("id = ?1", tenantId).firstResult();
        if (tenant == null) {
            throw new IllegalArgumentException("Tenant não encontrado: " + tenantId);
        }

        final var amountCents = sumCommissions(tenantId, month);
        final var dueDate = LocalDate.parse(month + "-01")
                        .plusDays(tenant.paymentTermsDays);

        final var invoice = Invoice.create(tenantId, month, amountCents,
                        "BRL", dueDate);
        invoice.persist();
        return invoice;
    }

    /** Faturas do tenant; com {@code month} informado, filtra pelo mês. Somente leitura. */
    public java.util.List<Invoice> listByTenant(final UUID tenantId, final String month) {
        if (month != null && !month.isBlank()) {
            final var invoice = this.invoiceRepository.findByTenantAndMonth(tenantId, month);
            return invoice != null ? java.util.List.of(invoice) : java.util.List.of();
        }
        return this.invoiceRepository.findByTenant(tenantId);
    }

    /**
     * Marca todas as faturas abertas com vencimento passado como OVERDUE.
     * Chamado periodicamente (job noturno) ou antes de permitir novos holds.</p>
     */
    @Transactional
    public void markOverdue() {
        final var overdue = invoiceRepository.findOverdue();
        overdue.forEach(Invoice::markAsOverdue);
    }

    /** Soma as comissões das reservas confirmadas no mês de referência. */
    private int sumCommissions(final UUID tenantId, final String month) {
        final var yearMonth = YearMonth.parse(month);
        final var start = yearMonth.atDay(1);
        final var end = yearMonth.atEndOfMonth();

        final var result = entityManager.createQuery(
                        "SELECT COALESCE(SUM(b.commissionAmount), 0) FROM Booking b "
                                + "WHERE b.tenantId = ?1 "
                                + "AND b.status = 'CONFIRMED' "
                                + "AND b.createdAt >= ?2 "
                                + "AND b.createdAt < ?3", java.math.BigDecimal.class)
                        .setParameter(1, tenantId)
                        .setParameter(2, start.atStartOfDay(java.time.ZoneOffset.UTC).toInstant())
                        .setParameter(3, end.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant())
                        .getSingleResult();

        return result != null ? result.intValue() : 0;
    }
}
