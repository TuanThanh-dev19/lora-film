package com.lorafilm.booking.common.util;

import com.lorafilm.booking.infrastructure.service.DailySequenceStore;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
public class BookingCodeGenerator {

    static final String SEQUENCE_NAME = "BOOKING";
    private static final String PREFIX = "LORAFILM";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final DailySequenceStore sequenceStore;
    private final Clock clock;

    public BookingCodeGenerator(DailySequenceStore sequenceStore, Clock clock) {
        this.sequenceStore = sequenceStore;
        this.clock = clock;
    }

    public String generate() {
        LocalDate businessDate = LocalDate.now(clock);
        long sequence = sequenceStore.nextValue(SEQUENCE_NAME, businessDate);
        if (sequence <= 0) {
            throw new IllegalStateException("Booking sequence must be positive");
        }
        return PREFIX + "-" + DATE_FORMAT.format(businessDate) + "-" + String.format("%06d", sequence);
    }
}
