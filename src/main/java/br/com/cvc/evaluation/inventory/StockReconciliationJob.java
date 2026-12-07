package br.com.cvc.evaluation.inventory;

import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.scheduler.Scheduled;

/**
 * Job noturno de reconciliação de estoque (M5.8).
 *
 * <p>Roda às 3h (UTC) por padrão; o horário vem de
 * {@code stock.reconciliation.cron} (ambiente: {@code STOCK_RECONCILIATION_CRON}).
 * Desligável em teste/ambiente sem broker via {@code stock.reconciliation.enabled}.</p>
 */
@ApplicationScoped
public class StockReconciliationJob {

    private final StockReconciliationService service;
    private final TenantHoldReconciliationService tenantService;
    private final boolean enabled;

    public StockReconciliationJob(final StockReconciliationService service,
                    final TenantHoldReconciliationService tenantService,
                    @ConfigProperty(name = "stock.reconciliation.enabled", defaultValue = "true") final boolean enabled) {
        this.service = service;
        this.tenantService = tenantService;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${stock.reconciliation.cron:0 0 3 * * ?}", identity = "stock-reconciliation")
    void nightly() {
        if (!this.enabled) {
            return;
        }
        this.service.reconcile();
        this.tenantService.reconcile();
    }
}
