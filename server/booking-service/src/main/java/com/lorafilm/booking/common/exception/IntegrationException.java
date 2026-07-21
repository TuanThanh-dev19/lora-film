package com.lorafilm.booking.common.exception;

import org.springframework.http.HttpStatus;

public class IntegrationException extends BaseException {

    public IntegrationException(String message) {
        super("INTEGRATION_UNAVAILABLE", message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public IntegrationException(String message, Throwable cause) {
        super("INTEGRATION_UNAVAILABLE", message, HttpStatus.SERVICE_UNAVAILABLE, cause);
    }
}
