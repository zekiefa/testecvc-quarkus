package br.com.cvc.evaluation.agency;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;

/**
 * Fatura mensal de comissão por agência (ADR-005).
 *
 * <p>Gerada automaticamente no fechamento do mês, soma todas as comissões das reservas
 * confirmadas no período. Status: em_aberto → paga → vencida (se passar do prazo).
 * Fatura vencida bloqueia novos holds da agência.</p>
 */
@Entity
@Table(name = "invoice")
public class Invoice extends PanacheEntityBase {

    public enum Status {
        OPEN, PAID, OVERDUE, CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Mês de referência da fatura (YYYY-MM). */
    @Column(nullable = false, length = 7)
    public String month;

    /** Valor total da comissão em centavos. */
    @Column(name = "amount_cents", nullable = false)
    public int amountCents;

    /** Moeda da comissão, ISO-4217. */
    @Column(name = "commission_currency", nullable = false, length = 3)
    public String commissionCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    public Status status;

    /** Data de vencimento da fatura. */
    @Column(name = "due_date", nullable = false)
    public LocalDate dueDate;

    @Column(name = "tenant_id", nullable = false)
    public UUID tenantId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    public Instant createdAt;

    /** Fábrica com as invariantes básicas. */
    public static Invoice create(final UUID tenantId, final String month, final int amountCents,
                    final String commissionCurrency, final LocalDate dueDate) {
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId is required");
        }
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException("month is required");
        }
        if (amountCents < 0) {
            throw new IllegalArgumentException("amountCents must not be negative");
        }
        if (commissionCurrency == null || commissionCurrency.isBlank()) {
            throw new IllegalArgumentException("commissionCurrency is required");
        }
        if (dueDate == null) {
            throw new IllegalArgumentException("dueDate is required");
        }
        final var invoice = new Invoice();
        invoice.tenantId = tenantId;
        invoice.month = month;
        invoice.amountCents = amountCents;
        invoice.commissionCurrency = commissionCurrency;
        invoice.dueDate = dueDate;
        invoice.status = Status.OPEN;
        return invoice;
    }

    public boolean isOverdue() {
        return status == Status.OPEN && dueDate.isBefore(java.time.LocalDate.now());
    }

    public void markAsPaid() {
        this.status = Status.PAID;
    }

    public void markAsOverdue() {
        this.status = Status.OVERDUE;
    }

    public void markAsCancelled() {
        this.status = Status.CANCELLED;
    }
}
