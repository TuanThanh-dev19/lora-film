package com.project.movieservice.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class SeatBulkCreateRequest {

    @NotEmpty(message = "Seats list cannot be empty")
    @Valid
    private List<SeatCreateItemRequest> seats;

    public SeatBulkCreateRequest() {
    }

    public List<SeatCreateItemRequest> getSeats() {
        return seats;
    }

    public void setSeats(List<SeatCreateItemRequest> seats) {
        this.seats = seats;
    }
}
