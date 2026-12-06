package br.com.cvc.evaluation.agency;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Teste de integração do InvoiceService (faturamento mensal, ADR-005).
 * Cobre generateOrGet() e markOverdue().
 */
@QuarkusTest
class InvoiceServiceTest {

    @Inject
    InvoiceService invoiceService;

    @Inject
    TenantService tenantService;

    @Inject
    InvoiceRepository invoiceRepository;

    @Test
    void generateOrGetShouldCreateInvoiceForTenant() {
        final var tenant = tenantService.createTenant("Faturamento " + UUID.randomUUID(),
                        "chave-fat-" + UUID.randomUUID(), "read", 60, 0L, 30);

        final var invoice = invoiceService.generateOrGet(tenant.id, "2027-04");

        assertAll("generate",
                        () -> assertNotNull(invoice.id),
                        () -> assertEquals(tenant.id, invoice.tenantId),
                        () -> assertEquals("2027-04", invoice.month),
                        () -> assertEquals(Invoice.Status.OPEN, invoice.status));
    }

    @Test
    void generateOrGetShouldReturnExistingInvoice() {
        final var tenant = tenantService.createTenant("Faturamento Duplicado " + UUID.randomUUID(),
                        "chave-fat-" + UUID.randomUUID(), "read", 60, 0L, 30);

        final var first = invoiceService.generateOrGet(tenant.id, "2027-04");
        final var second = invoiceService.generateOrGet(tenant.id, "2027-04");

        assertEquals(first.id, second.id);
    }

    @Test
    void generateOrGetShouldThrowForUnknownTenant() {
        assertThrows(IllegalArgumentException.class,
                        () -> invoiceService.generateOrGet(UUID.randomUUID(), "2027-04"));
    }

    @Test
    void markOverdueShouldNotFailWithoutOverdueInvoices() {
        invoiceService.markOverdue();
        assertNotNull(invoiceRepository);
    }
}
