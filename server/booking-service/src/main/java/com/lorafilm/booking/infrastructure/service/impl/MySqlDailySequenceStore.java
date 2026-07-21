package com.lorafilm.booking.infrastructure.service.impl;

import com.lorafilm.booking.infrastructure.service.DailySequenceStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Repository
public class MySqlDailySequenceStore implements DailySequenceStore {

    private static final String ENSURE_ROW_SQL = """
            INSERT IGNORE INTO booking_sequence_numbers (sequence_name, sequence_date, current_value)
            VALUES (?, ?, 0)
            """;
    private static final String ALLOCATE_SQL = """
            UPDATE booking_sequence_numbers
            SET current_value = LAST_INSERT_ID(current_value + 1),
                updated_at = CURRENT_TIMESTAMP
            WHERE sequence_name = ? AND sequence_date = ?
            """;
    private static final String CURRENT_CONNECTION_VALUE_SQL = "SELECT LAST_INSERT_ID()";

    private final JdbcTemplate jdbcTemplate;

    public MySqlDailySequenceStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public long nextValue(String sequenceName, LocalDate sequenceDate) {
        jdbcTemplate.update(ENSURE_ROW_SQL, sequenceName, sequenceDate);
        jdbcTemplate.update(ALLOCATE_SQL, sequenceName, sequenceDate);
        Long value = jdbcTemplate.queryForObject(CURRENT_CONNECTION_VALUE_SQL, Long.class);
        if (value == null) {
            throw new IllegalStateException("Database did not return an allocated sequence value");
        }
        return value;
    }
}
