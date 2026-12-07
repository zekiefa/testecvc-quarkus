package br.com.cvc.evaluation.agency;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Fatura mensal da agência no contrato v2 do serviço.
 */
public record InvoiceResponse(UUID id, String month, int amountCents, String currency,
                String status, LocalDate dueDate, Instant createdAt) {

    public static InvoiceResponse from(final Invoice invoice) {
        return new InvoiceResponse(invoice.id, invoice.month, invoice.amountCents,
                        invoice.commissionCurrency, invoice.status.name(), invoice.dueDate,
                        invoice.createdAt);
    }
}
