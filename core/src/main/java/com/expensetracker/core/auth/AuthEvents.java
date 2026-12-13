package com.expensetracker.core.auth;

/**
 * Events published inside the auth module. They carry the raw one-time token so the email can be sent
 * after the transaction commits; they are never persisted.
 */
final class AuthEvents {

    private AuthEvents() {
    }

    record VerificationRequested(String email, String displayName, String token) {
    }

    record PasswordResetRequested(String email, String displayName, String token) {
    }
}
