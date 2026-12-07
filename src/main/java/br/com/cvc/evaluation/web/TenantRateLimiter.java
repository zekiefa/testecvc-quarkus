package br.com.cvc.evaluation.web;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Rate limit por agência (ADR-005, M5.7): janela fixa de um minuto.
 *
 * <p>Em memória porque o serviço roda em uma instância: uma janela distribuída
 * exigiria Redis/banco e não é necessária para o volume atual. Se o serviço
 * escalar horizontalmente, trocar por um contador compartilhado.</p>
 */
@ApplicationScoped
public class TenantRateLimiter {

    private record Window(Instant start, AtomicInteger count) {
    }

    private final ConcurrentHashMap<java.util.UUID, Window> windows = new ConcurrentHashMap<>();

    /**
     * Registra uma requisição da agência. {@code limitPerMin <= 0} significa sem limite.
     *
     * @return {@code true} se dentro do limite, {@code false} se excedeu
     */
    public boolean tryAcquire(final java.util.UUID tenantId, final int limitPerMin) {
        if (limitPerMin <= 0) {
            return true;
        }
        final var minute = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        final var window = this.windows.compute(tenantId, (id, current) -> {
            if (current == null || !current.start().equals(minute)) {
                return new Window(minute, new AtomicInteger(1));
            }
            current.count().incrementAndGet();
            return current;
        });
        return window.count().get() <= limitPerMin;
    }

    /** Usado nos testes para não herdar janela de outra execução. */
    void reset() {
        this.windows.clear();
    }
}
