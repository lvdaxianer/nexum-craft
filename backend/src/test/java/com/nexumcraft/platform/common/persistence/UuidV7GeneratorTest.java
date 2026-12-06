package com.nexumcraft.platform.common.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UuidV7GeneratorTest {

    @Test
    void generatesRfc9562VersionSevenIdentifiers() {
        UUID id = new UuidV7Generator(Clock.fixed(Instant.ofEpochMilli(1_735_000_000_123L), ZoneOffset.UTC))
                .next();

        assertEquals(7, id.version());
        assertEquals(2, id.variant());
        assertEquals(1_735_000_000_123L, UuidV7Generator.unixMillis(id));
    }

    @Test
    void keepsSameMillisecondIdentifiersUniqueAndMonotonic() {
        Clock clock = Clock.fixed(Instant.ofEpochMilli(1_735_000_000_123L), ZoneOffset.UTC);
        UuidV7Generator generator = new UuidV7Generator(clock);

        List<UUID> ids = IntStream.range(0, 128).mapToObj(ignored -> generator.next()).toList();

        assertEquals(128, new HashSet<>(ids).size());
        assertTrue(IntStream.range(1, ids.size()).allMatch(index -> ids.get(index - 1).compareTo(ids.get(index)) < 0));
    }

    @Test
    void clampsClockRollbackAndContinuesMonotonically() {
        MutableClock clock = new MutableClock(1_735_000_000_123L);
        UuidV7Generator generator = new UuidV7Generator(clock);

        UUID first = generator.next();
        clock.setMillis(1_734_999_999_000L);
        UUID second = generator.next();

        assertNotEquals(first, second);
        assertTrue(first.compareTo(second) < 0);
        assertEquals(UuidV7Generator.unixMillis(first), UuidV7Generator.unixMillis(second));
    }

    @Test
    void remainsUniqueWhenCalledConcurrently() throws Exception {
        UuidV7Generator generator = new UuidV7Generator(
                Clock.fixed(Instant.ofEpochMilli(1_735_000_000_123L), ZoneOffset.UTC));
        var executor = java.util.concurrent.Executors.newFixedThreadPool(8);

        try {
            Set<UUID> ids = executor.invokeAll(
                            IntStream.range(0, 128)
                                    .mapToObj(ignored -> (java.util.concurrent.Callable<UUID>) generator::next)
                                    .toList())
                    .stream()
                    .map(future -> {
                        try {
                            return future.get();
                        } catch (Exception exception) {
                            throw new AssertionError(exception);
                        }
                    })
                    .collect(java.util.stream.Collectors.toSet());

            assertEquals(128, ids.size());
        } finally {
            executor.shutdownNow();
        }
    }

    private static final class MutableClock extends Clock {
        private long millis;

        private MutableClock(long millis) {
            this.millis = millis;
        }

        private void setMillis(long millis) {
            this.millis = millis;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }
}
