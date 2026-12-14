package com.expensetracker.core.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
class User {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String email;

    /** Null for an account made through a sign-in provider until the user sets a password. */
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "base_currency", nullable = false)
    private String baseCurrency;

    @Column(name = "time_zone", nullable = false)
    private String timeZone;

    @Column(name = "month_start_day", nullable = false)
    private short monthStartDay;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    User(String email, String passwordHash, String displayName, Instant now) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.emailVerified = false;
        this.baseCurrency = "INR";
        this.timeZone = "Asia/Kolkata";
        this.monthStartDay = 1;
        this.createdAt = now;
        this.updatedAt = now;
    }

    UUID getId() {
        return id;
    }

    String getEmail() {
        return email;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    boolean hasPassword() {
        return passwordHash != null;
    }

    String getDisplayName() {
        return displayName;
    }

    boolean isEmailVerified() {
        return emailVerified;
    }

    String getBaseCurrency() {
        return baseCurrency;
    }

    String getTimeZone() {
        return timeZone;
    }

    int getMonthStartDay() {
        return monthStartDay;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    void changePassword(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    void markEmailVerified(Instant now) {
        this.emailVerified = true;
        this.updatedAt = now;
    }

    void updateProfile(String displayName, String baseCurrency, String timeZone, int monthStartDay, Instant now) {
        this.displayName = displayName;
        this.baseCurrency = baseCurrency;
        this.timeZone = timeZone;
        this.monthStartDay = (short) monthStartDay;
        this.updatedAt = now;
    }
}
