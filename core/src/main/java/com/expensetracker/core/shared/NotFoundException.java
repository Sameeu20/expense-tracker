package com.expensetracker.core.shared;

import org.springframework.http.HttpStatus;

/** 404 for a resource that does not exist or belongs to another user; the two are never told apart. */
public class NotFoundException extends ApiException {

    public NotFoundException(String what) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " not found.");
    }
}
