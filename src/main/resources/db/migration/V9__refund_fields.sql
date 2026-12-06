-- M5.6 — reembolso de cancelamento por agência (ADR-005)
-- Campos para rastrear reembolso proporcional da comissão.

ALTER TABLE booking
    ADD COLUMN refund_amount_cents INT DEFAULT 0 CHECK (refund_amount_cents >= 0),
    ADD COLUMN refunded_at TIMESTAMPTZ,
    ADD COLUMN refund_reason TEXT;

CREATE INDEX booking_refund_reason_idx ON booking (refund_reason) WHERE refund_reason IS NOT NULL;
