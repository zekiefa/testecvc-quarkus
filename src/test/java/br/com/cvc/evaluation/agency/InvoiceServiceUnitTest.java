package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/**
 * Teste puro de unidade para Invoice (sem Quarkus).
 * Cobre create(), isOverdue(), markAsPaid().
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
        assertNotNull(invoice.tenantId);
    }

    @Test
    void invoiceIsOverdueWhenPastDueDateAndOpen() {
        // Data de vencimento no passado
        final var invoice = Invoice.create(UUID.randomUUID(), "2020-04", 100000, "BRL",
                        LocalDate.of(2020, 4, 1));
        assertTrue(invoice.isOverdue());
    }

    @Test
    void invoiceIsNotOverdueWhenPaid() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2020-04", 100000, "BRL",
                        LocalDate.of(2020, 4, 1));
        invoice.markAsPaid();
        assertEquals(Invoice.Status.PAID, invoice.status);
        assertTrue(!invoice.isOverdue());
    }

    @Test
    void invoiceIsNotOverdueWhenFutureDate() {
        final var invoice = Invoice.create(UUID.randomUUID(), "2099-12", 100000, "BRL",
                        LocalDate.of(2099, 12, 31));
        assertTrue(!invoice.isOverdue());
    }

    @Test
    void createShouldRejectNullTenantId() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(null, "2027-04", 100000, "BRL", LocalDate.now()));
    }

    @Test
    void createShouldRejectBlankMonth() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "", 100000, "BRL", LocalDate.now()));
    }

    @Test
    void createShouldRejectNegativeAmount() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", -100, "BRL",
                                        LocalDate.now()));
    }

    @Test
    void createShouldRejectNullCurrency() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", 100000, null,
                                        LocalDate.now()));
    }

    @Test
    void createShouldRejectNullDueDate() {
        assertThrows(IllegalArgumentException.class,
                        () -> Invoice.create(UUID.randomUUID(), "2027-04", 100000, "BRL", null));
    }
}
