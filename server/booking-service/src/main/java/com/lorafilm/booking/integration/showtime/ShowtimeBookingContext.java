package com.lorafilm.booking.integration.showtime;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ShowtimeBookingContext(
        Long showtimeId,
        Long movieId,
        Long cinemaId,
        Long auditoriumId,
        String status,
        Instant startAt,
        Instant endAt,
        List<Long> seatIds,
        BigDecimal ticketAmount,
        BigDecimal promotionDiscount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        String currency,
        Instant expiresAt) {
}
