package br.com.cvc.evaluation.agency;

import java.time.Instant;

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
 * Agência (tenant) do bedbank B2B (ADR-005). Cada agência tem sua própria API key,
 * escopo de acesso, limite de crédito e rate limit. Dados são particionados por
 * tenant_id; uma agência não enxerga reservas/faturas de outra.
 */
@Entity
@Table(name = "api_tenant")
public class Tenant extends PanacheEntityBase {

    public enum Status {
        ACTIVE, INACTIVE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public java.util.UUID id;

    /** Nome da agência (ex.: "Serra Negra Operadora"). */
    @Column(nullable = false)
    public String name;

    /** Hash SHA-256 da API key; a chave em claro nunca é gravada nem devolvida. */
    @Column(name = "api_key_hash", nullable = false, unique = true)
    public String apiKeyHash;

    /** Escopos: "read" ou "read,write". */
    @Column(name = "scopes", nullable = false, length = 20)
    public String scopes;

    /** Requisições por minuto permitidas para esta chave (0 = sem limite explícito). */
    @Column(name = "rate_limit_per_min", nullable = false)
    public int rateLimitPerMin;

    /** Limite de crédito em centavos; fatura vencida bloqueia novos holds. */
    @Column(name = "credit_limit_cents", nullable = false)
    public long creditLimitCents;

    /** Dias de prazo de pagamento da fatura (default 30). */
    @Column(name = "payment_terms_days", nullable = false)
    public int paymentTermsDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Status status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    public Instant createdAt;

    /** Fábrica com as invariantes básicas. */
    public static Tenant create(final String name, final String apiKeyHash,
                    final String scopes, final int rateLimitPerMin, final long creditLimitCents,
                    final int paymentTermsDays) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (apiKeyHash == null || apiKeyHash.isBlank()) {
            throw new IllegalArgumentException("apiKeyHash is required");
        }
        final var tenant = new Tenant();
        tenant.name = name;
        tenant.apiKeyHash = apiKeyHash;
        tenant.scopes = scopes;
        tenant.rateLimitPerMin = rateLimitPerMin;
        tenant.creditLimitCents = creditLimitCents;
        tenant.paymentTermsDays = paymentTermsDays;
        tenant.status = Status.ACTIVE;
        return tenant;
    }

    public boolean hasScope(final String scope) {
        return scopes != null && scopes.contains(scope);
    }
}
