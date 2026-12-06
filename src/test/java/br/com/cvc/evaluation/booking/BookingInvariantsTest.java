package br.com.cvc.evaluation.booking;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

/**
 * Invariantes de {@link Booking#create} (ADR-005). QuarkusTest para que o
 * quarkus-jacoco capture a cobertura do código de produção.
 */
@QuarkusTest
class BookingInvariantsTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);
    private static final List<NightlyRate> ONE_NIGHT = List.of(
                    new NightlyRate(CHECK_IN.toString(), BigDecimal.valueOf(100), BigDecimal.ZERO));

    private static Booking create(final String key, final String subject, final LocalDate in,
                    final LocalDate out, final int adults, final List<NightlyRate> nights) {
        return Booking.create(key, subject, 1, 1, in, out, adults, 0, "BRL",
                        BigDecimal.valueOf(100), BigDecimal.valueOf(12), "BRL", null,
                        java.util.UUID.randomUUID(), nights);
    }

    @Test
    void blankIdempotencyKeyShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                        () -> create(" ", "user", CHECK_IN, CHECK_OUT, 1, ONE_NIGHT));
    }

    @Test
    void blankSubjectShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                        () -> create("key", "", CHECK_IN, CHECK_OUT, 1, ONE_NIGHT));
    }

    @Test
    void checkOutBeforeCheckInShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                        () -> create("key", "user", CHECK_OUT, CHECK_IN, 1, ONE_NIGHT));
    }

    @Test
    void adultsBelowOneShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                        () -> create("key", "user", CHECK_IN, CHECK_OUT, 0, ONE_NIGHT));
    }

    @Test
    void emptyNightlyBreakdownShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                        () -> create("key", "user", CHECK_IN, CHECK_OUT, 1, List.of()));
    }
}
