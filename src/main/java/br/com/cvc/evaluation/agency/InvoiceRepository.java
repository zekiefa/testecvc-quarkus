package br.com.cvc.evaluation.agency;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.hibernate.orm.panache.PanacheRepository;

@ApplicationScoped
public class InvoiceRepository implements PanacheRepository<Invoice> {

    public List<Invoice> findByTenant(final UUID tenantId) {
        return find("tenantId = ?1 order by month desc", tenantId).list();
    }

    public List<Invoice> findOpenInvoices() {
        return find("status = ?1", Invoice.Status.OPEN).list();
    }

    public List<Invoice> findOverdue() {
        return find("status = ?1 and dueDate < ?2", Invoice.Status.OPEN,
                        java.time.LocalDate.now()).list();
    }

    public Invoice findByTenantAndMonth(final UUID tenantId, final String month) {
        return find("tenantId = ?1 and month = ?2", tenantId, month).firstResult();
    }
}
