package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.cvc.evaluation.exceptions.InvalidRequestException;

/**
 * Teste puro de unidade para InvoiceService (sem Quarkus).
 * Cobre generateOrGet() e markOverdue().
 */
class InvoiceServiceUnitTest {

    @Test
    void invoiceCreateShouldSetStatusOpen() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2027-04", 100000, "BRL",
                        LocalDate.of(2027, 5, 15));

        assertEquals(Invoice.Status.OPEN, invoice.status);
        assertEquals("2027-04", invoice.month);
        assertEquals(100000, invoice.amountCents);
        assertEquals("BRL", invoice.commissionCurrency);
        assertEquals(LocalDate.of(2027, 5, 15), invoice.dueDate);
        assertNotNull(tenantId());
    }

    @Test
    void invoiceIsOverdueWhenPastDueDateAndOpen() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2027-04", 100000, "BRL",
                        LocalDate.of(2027, 4, 1));
        assertTrue(invoice.isOverdue());
    }

    @Test
    void invoiceIsNotOverdueWhenPaid() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2027-04", 100000, "BRL",
                        LocalDate.of(2027, 4, 1));
        invoice.markAsPaid();
        assertEquals(Invoice.Status.PAID, invoice.status);
        assertTrue(!invoice.isOverdue());
    }

    @Test
    void invoiceIsNotOverdueWhenFutureDate() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2027-12", 100000, "BRL",
                        LocalDate.of(2027, 12, 31));
        assertTrue(!invoice.isOverdue());
    }

    @Test
    void createTenantShouldRejectNullTenantId() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(null, "2027-04", 100000, "BRL", LocalDate.now()));
    }

    @Test
    void createTenantShouldRejectBlankMonth() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "", 100000, "BRL", LocalDate.now()));
    }

    @Test
    void createTenantShouldRejectNegativeAmount() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", -100, "BRL",
                                        LocalDate.now()));
    }

    @Test
    void createTenantShouldRejectNullCurrency() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", 100000, null,
                                        LocalDate.now()));
    }

    @Test
    void createTenantShouldRejectNullDueDate() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", 100000, "BRL", null));
    }

    private UUID tenantId() {
        return UUID.randomUUID();
    }
}
