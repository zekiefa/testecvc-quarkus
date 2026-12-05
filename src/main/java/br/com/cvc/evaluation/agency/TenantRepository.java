package br.com.cvc.evaluation.agency;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.hibernate.orm.panache.PanacheRepository;

@ApplicationScoped
public class TenantRepository implements PanacheRepository<Tenant> {

    public Tenant findByApiKeyHash(final String apiKeyHash) {
        return find("apiKeyHash", apiKeyHash).firstResult();
    }
}
