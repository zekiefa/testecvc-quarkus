-- M5.2 — hold/confirm do broker na reserva (ADR-005)
-- A reserva agora referencia o hold do broker que bloqueou o estoque.
-- hold_id e nulo para reservas criadas antes do M5 (retrocompatibilidade).

ALTER TABLE booking
    ADD COLUMN hold_id UUID;

CREATE INDEX booking_hold_idx ON booking (hold_id);
