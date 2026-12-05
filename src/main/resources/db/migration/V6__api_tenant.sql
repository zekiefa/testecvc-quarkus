-- M5.1 — multi-tenant: agências (ADR-005)
-- Cada agência tem sua API key (hash SHA-256), escopo, rate limit e crédito.
-- A chave em claro nunca é gravada nem devolvida.

CREATE TABLE api_tenant
(
    id               UUID PRIMARY KEY,
    name             TEXT        NOT NULL,
    api_key_hash     TEXT        NOT NULL UNIQUE,
    scopes           TEXT        NOT NULL,
    rate_limit_per_min INTEGER   NOT NULL DEFAULT 0,
    credit_limit_cents BIGINT    NOT NULL DEFAULT 0,
    status           TEXT        NOT NULL DEFAULT 'ACTIVE',
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT api_tenant_scopes_valid CHECK (scopes IN ('read', 'read,write')),
    CONSTRAINT api_tenant_status_valid CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- Particionar reservas por agência (M5.1). tenant_id é nulo para reservas criadas
-- antes do M5 (retrocompatibilidade).
ALTER TABLE booking
    ADD COLUMN tenant_id UUID REFERENCES api_tenant (id);

CREATE INDEX booking_tenant_idx ON booking (tenant_id);
