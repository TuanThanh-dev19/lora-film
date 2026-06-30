package com.project.movieservice.dto.request;

import jakarta.validation.constraints.NotBlank;

public class SeatStatusUpdateRequest {

    @NotBlank(message = "Seat status is required")
    private String status;

    public SeatStatusUpdateRequest() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
