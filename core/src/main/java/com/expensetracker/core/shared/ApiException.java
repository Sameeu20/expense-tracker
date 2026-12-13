package com.expensetracker.core.shared;

import org.springframework.http.HttpStatus;

/**
 * An error that maps to an HTTP response with a stable machine-readable {@code code}, for example
 * {@code EMAIL_TAKEN}. Clients switch on the code, never on the message.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
