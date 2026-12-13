package com.expensetracker.core.shared;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the signed-in user's id from the access token. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
