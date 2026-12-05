-- M5.3 — comissão paga pelo hotel/agência (ADR-005)
-- O hóspede paga a tarifa líquida (sem markup); a comissão é registrada na reserva
-- e faturada mensalmente por agência (M5.4).

ALTER TABLE booking
    ADD COLUMN commission_amount NUMERIC(12, 2),
    ADD COLUMN commission_currency CHAR(3);

COMMENT ON COLUMN booking.commission_amount IS 'Comissão paga pelo hotel/agência sobre a tarifa líquida (commission-bps × total)';
COMMENT ON COLUMN booking.commission_currency IS 'Moeda da comissão, ISO-4217 (igual à da reserva)';
