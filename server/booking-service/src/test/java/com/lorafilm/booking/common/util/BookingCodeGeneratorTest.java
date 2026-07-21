package com.lorafilm.booking.common.util;

import com.lorafilm.booking.infrastructure.service.DailySequenceStore;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class BookingCodeGeneratorTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Test
    void generatesRequiredFormatAndIncreasingSequence() {
        InMemoryDailySequenceStore store = new InMemoryDailySequenceStore();
        BookingCodeGenerator generator = generatorAt("2026-07-20T03:00:00Z", store);

        assertThat(generator.generate()).isEqualTo("LORAFILM-20260720-000001");
        assertThat(generator.generate()).isEqualTo("LORAFILM-20260720-000002");
    }

    @Test
    void startsAnIndependentSequenceOnANewBusinessDate() {
        InMemoryDailySequenceStore store = new InMemoryDailySequenceStore();

        assertThat(generatorAt("2026-07-20T03:00:00Z", store).generate())
                .isEqualTo("LORAFILM-20260720-000001");
        assertThat(generatorAt("2026-07-21T03:00:00Z", store).generate())
                .isEqualTo("LORAFILM-20260721-000001");
    }

    @Test
    void concurrentCallsNeverProduceDuplicates() throws Exception {
        int calls = 200;
        InMemoryDailySequenceStore store = new InMemoryDailySequenceStore();
        BookingCodeGenerator generator = generatorAt("2026-07-20T03:00:00Z", store);

        List<String> codes;
        try (var executor = Executors.newFixedThreadPool(16)) {
            codes = executor.invokeAll(IntStream.range(0, calls)
                            .mapToObj(index -> (java.util.concurrent.Callable<String>) generator::generate)
                            .toList())
                    .stream()
                    .map(future -> {
                        try {
                            return future.get();
                        } catch (Exception exception) {
                            throw new AssertionError(exception);
                        }
                    })
                    .toList();
        }

        assertThat(new HashSet<>(codes)).hasSize(calls);
        assertThat(codes).allMatch(code -> code.matches("LORAFILM-20260720-\\d{6,}"));
    }

    private static BookingCodeGenerator generatorAt(String instant, DailySequenceStore store) {
        Clock clock = Clock.fixed(Instant.parse(instant), BUSINESS_ZONE);
        return new BookingCodeGenerator(store, clock);
    }

    private static final class InMemoryDailySequenceStore implements DailySequenceStore {
        private final Map<Key, AtomicLong> values = new ConcurrentHashMap<>();

        @Override
        public long nextValue(String sequenceName, LocalDate sequenceDate) {
            return values.computeIfAbsent(new Key(sequenceName, sequenceDate), ignored -> new AtomicLong())
                    .incrementAndGet();
        }

        private record Key(String name, LocalDate date) { }
    }
}
