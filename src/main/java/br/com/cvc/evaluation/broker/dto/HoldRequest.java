package br.com.cvc.evaluation.broker.dto;

import java.time.LocalDate;

/**
 * Requisição de hold (bloqueio temporário de estoque) para o contrato v2 do broker.
 *
 * <p>Os campos {@code hotelId}, {@code adults} e {@code children} não vão para o broker
 * (ele aloca por {@code roomTypeId}); existem para que a confirmação consiga replicar a
 * reserva no domínio do serviço com preço e hóspedes corretos.</p>
 */
public record HoldRequest(java.util.UUID apiClientId, long roomTypeId, long ratePlanId,
                LocalDate checkIn, LocalDate checkOut, int allotmentPerNight,
                Long hotelId, Integer adults, Integer children) {

    /** Construtor de compatibilidade: hold sem dados de reserva (só bloqueio). */
    public HoldRequest(final java.util.UUID apiClientId, final long roomTypeId, final long ratePlanId,
                    final LocalDate checkIn, final LocalDate checkOut, final int allotmentPerNight) {
        this(apiClientId, roomTypeId, ratePlanId, checkIn, checkOut, allotmentPerNight, null, null, null);
    }
}
