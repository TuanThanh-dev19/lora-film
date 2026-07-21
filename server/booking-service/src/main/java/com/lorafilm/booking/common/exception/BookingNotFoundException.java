package com.lorafilm.booking.common.exception;

import org.springframework.http.HttpStatus;

public class BookingNotFoundException extends BusinessException {

    public BookingNotFoundException(Long id) {
        super("BOOKING_NOT_FOUND", "Booking not found", HttpStatus.NOT_FOUND);
    }

    public BookingNotFoundException(String identifier) {
        super("BOOKING_NOT_FOUND", "Booking not found", HttpStatus.NOT_FOUND);
    }
}
