package com.lorafilm.booking.common.constant;

public final class ApiConstants {

    private ApiConstants() {
    }

    public static final String BOOKING_ENDPOINT = "/api/bookings";
    public static final String SEAT_RESERVATION_ENDPOINT = "/api/seat-reservations";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    public static final String HEADER_IDEMPOTENCY_KEY = "X-Idempotency-Key";
}
