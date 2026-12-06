-- M5.4 — faturamento mensal por agência (ADR-005)
-- Fatura mensal de comissão, gerada a partir das reservas confirmadas.

CREATE TABLE invoice
(
    id               UUID PRIMARY KEY,
    tenant_id        UUID      NOT NULL,
    month            TEXT      NOT NULL,
    amount_cents     BIGINT    NOT NULL CHECK (amount_cents >= 0),
    commission_currency CHAR(3) NOT NULL,
    status           TEXT      NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'PAID', 'OVERDUE', 'CANCELLED')),
    due_date         DATE      NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT invoice_tenant_fk FOREIGN KEY (tenant_id) REFERENCES api_tenant (id),
    CONSTRAINT invoice_tenant_month_unique UNIQUE (tenant_id, month)
);

CREATE INDEX invoice_tenant_idx ON invoice (tenant_id);
CREATE INDEX invoice_status_idx ON invoice (status);
CREATE INDEX invoice_due_date_idx ON invoice (due_date);

-- Prazo de pagamento em dias da fatura (default 30).
ALTER TABLE api_tenant
    ADD COLUMN payment_terms_days INT NOT NULL DEFAULT 30 CHECK (payment_terms_days > 0);

-- tenant_id na reserva para faturamento por agência (M5.4).
ALTER TABLE booking
    ADD COLUMN tenant_id UUID REFERENCES api_tenant (id);

CREATE INDEX booking_tenant_idx ON booking (tenant_id);
