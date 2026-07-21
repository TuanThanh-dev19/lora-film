package com.lorafilm.booking.infrastructure.service;

import com.lorafilm.booking.infrastructure.service.impl.MySqlDailySequenceStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MySqlDailySequenceStoreTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void allocatesWithUniqueRowAndAtomicDatabaseIncrement() {
        MySqlDailySequenceStore store = new MySqlDailySequenceStore(jdbcTemplate);
        LocalDate date = LocalDate.of(2026, 7, 20);
        when(jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class)).thenReturn(42L);

        long value = store.nextValue("BOOKING", date);

        assertThat(value).isEqualTo(42L);
        InOrder order = inOrder(jdbcTemplate);
        order.verify(jdbcTemplate).update(
                argThat(sql -> sql.toUpperCase().contains("INSERT IGNORE") && !sql.toUpperCase().contains("MAX(")),
                eq("BOOKING"),
                eq(date));
        order.verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("LAST_INSERT_ID(current_value + 1)") && !sql.toUpperCase().contains("MAX(")),
                eq("BOOKING"),
                eq(date));
        order.verify(jdbcTemplate).queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }
}
