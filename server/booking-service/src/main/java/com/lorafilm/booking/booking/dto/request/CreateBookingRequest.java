package com.lorafilm.booking.booking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CreateBookingRequest {

    @NotEmpty(message = "Reservation IDs are required")
    @Size(max = 8, message = "A booking can contain at most 8 reservations")
    private List<@NotBlank(message = "Reservation ID must not be blank") String> reservationIds;

    public CreateBookingRequest() {
    }

    public CreateBookingRequest(List<String> reservationIds) {
        this.reservationIds = reservationIds;
    }

    public List<String> getReservationIds() {
        return reservationIds;
    }

    public void setReservationIds(List<String> reservationIds) {
        this.reservationIds = reservationIds;
    }
}
