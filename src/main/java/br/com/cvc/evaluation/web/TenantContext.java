package br.com.cvc.evaluation.web;

import br.com.cvc.evaluation.agency.Tenant;

import jakarta.enterprise.context.RequestScoped;

/**
 * Agência autenticada no request corrente. O {@code TenantAuthFilter} preenche;
 * os recursos leem daqui para não confiar em parâmetro de query.
 */
@RequestScoped
public class TenantContext {

    private Tenant tenant;

    public void set(final Tenant tenant) {
        this.tenant = tenant;
    }

    /** @throws IllegalStateException se lido sem autenticação (o filtro deveria ter barrado). */
    public Tenant require() {
        if (this.tenant == null) {
            throw new IllegalStateException("request not authenticated");
        }
        return this.tenant;
    }
}
