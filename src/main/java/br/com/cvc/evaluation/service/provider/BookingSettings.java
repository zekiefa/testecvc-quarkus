package br.com.cvc.evaluation.service.provider;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Configuração de negócio da reserva ({@code booking.*}).
 *
 * <p>Qualquer prefixo {@code booking} precisa estar declarado aqui: o SmallRye valida que
 * nenhuma chave sob o prefixo fique sem destino (SRCFG00050).</p>
 */
@ConfigMapping(prefix = "booking")
public interface BookingSettings {
    /**
     * Taxa ao hóspede em <b>basis points</b> (0 = sem markup — ADR-005: modelo de
     * comissão, o hóspede paga a tarifa líquida em paridade com o balcão).
     *
     * <p>A unidade é decisão fechada (ADR-004); o <b>valor</b> é de produto e pode
     * mudar. Vem de {@code booking.fee-bps} (ambiente: {@code BOOKING_FEE_BPS}).</p>
     */
    @WithDefault("0")
    int feeBps();

    /**
     * Comissão paga pelo hotel/agência sobre a tarifa líquida, em <b>basis points</b>
     * (1200 = 12,00% — ADR-005). Registrada em {@code commission_amount} na reserva.
     *
     * <p>Vem de {@code booking.commission-bps} (ambiente: {@code BOOKING_COMMISSION_BPS}).</p>
     */
    @WithDefault("1200")
    int commissionBps();

    /**
     * Período máximo de uma estadia, em noites.
     *
     * <p>Limite único da aplicação: reserva, criação e inventário leem daqui. Vem de
     * {@code booking.max-nights} (ambiente: {@code BOOKING_MAX_NIGHTS}), padrão 30.</p>
     */
    @WithDefault("30")
    int maxNights();

    /**
     * Janela de arrependimento em dias (CDC art. 49): dentro dela o cancelamento
     * reembolsa 100% da comissão; fora, reembolso proporcional às noites não usadas.
     *
     * <p>Vem de {@code booking.refund-window-days} (ambiente:
     * {@code BOOKING_REFUND_WINDOW_DAYS}), padrão 7.</p>
     */
    @WithDefault("7")
    int refundWindowDays();

    /** Moeda do snapshot de preço, ISO-4217. */
    String currency();

    /**
     * Quantos quartos deste tipo existem por noite quando o inventário é materializado.
     * Premissa nossa, não dado do broker (ADR-002): 1 por quarto/noite.
     */
    @WithDefault("1")
    int defaultCapacity();
}
