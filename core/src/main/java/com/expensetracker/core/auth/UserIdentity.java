package com.expensetracker.core.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A provider account (for example a Google account) that can sign in as a user. */
@Entity
@Table(name = "user_identities")
class UserIdentity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String provider;

    @Column(nullable = false)
    private String subject;

    private String email;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_login_at", nullable = false)
    private Instant lastLoginAt;

    protected UserIdentity() {
    }

    UserIdentity(UUID userId, String provider, String subject, String email, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.provider = provider;
        this.subject = subject;
        this.email = email;
        this.createdAt = now;
        this.lastLoginAt = now;
    }

    UUID getUserId() {
        return userId;
    }

    String getProvider() {
        return provider;
    }

    void signedIn(String email, Instant now) {
        this.email = email;
        this.lastLoginAt = now;
    }
}
