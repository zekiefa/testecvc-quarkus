package br.com.cvc.evaluation.agency;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Configuração de agências ({@code tenant.*}).
 */
@ConfigMapping(prefix = "tenant")
public interface TenantSettings {

    /**
     * Prazo padrão de pagamento da fatura, em dias, quando o cadastro não informa.
     * Um mês por padrão. Vem de {@code tenant.default-payment-terms-days}
     * (ambiente: {@code TENANT_DEFAULT_PAYMENT_TERMS_DAYS}).
     */
    @WithDefault("30")
    int defaultPaymentTermsDays();
}
