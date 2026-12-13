package com.expensetracker.core.auth;

import java.util.UUID;

/** Published inside the signup transaction, so listeners that run synchronously commit or roll back with it. */
public record UserRegistered(UUID userId) {
}
