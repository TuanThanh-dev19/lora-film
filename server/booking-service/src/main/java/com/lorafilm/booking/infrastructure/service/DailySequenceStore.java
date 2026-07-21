package com.lorafilm.booking.infrastructure.service;

import java.time.LocalDate;

public interface DailySequenceStore {

    long nextValue(String sequenceName, LocalDate sequenceDate);
}
