package com.lorafilm.booking.booking.dto.request;

import jakarta.validation.constraints.Size;

public class CancelBookingRequest {

    @Size(max = 50, message = "Cancel reason code must not exceed 50 characters")
    private String reasonCode;

    @Size(max = 2000, message = "Cancel reason detail must not exceed 2000 characters")
    private String reasonDetail;

    public CancelBookingRequest() {
    }

    public CancelBookingRequest(String reasonCode, String reasonDetail) {
        this.reasonCode = reasonCode;
        this.reasonDetail = reasonDetail;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public void setReasonCode(String reasonCode) {
        this.reasonCode = reasonCode;
    }

    public String getReasonDetail() {
        return reasonDetail;
    }

    public void setReasonDetail(String reasonDetail) {
        this.reasonDetail = reasonDetail;
    }
}
