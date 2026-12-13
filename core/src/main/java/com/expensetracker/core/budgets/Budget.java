package com.expensetracker.core.budgets;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "budgets")
class Budget {

    static final List<Integer> DEFAULT_THRESHOLDS = List.of(50, 80, 100);

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    /** {@code null} for the overall budget. */
    @Column(name = "category_id")
    private UUID categoryId;

    @Column(nullable = false)
    private String period;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false)
    private String currency;

    @Column(name = "alert_thresholds", nullable = false)
    private String alertThresholds;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Budget() {
    }

    Budget(UUID userId, UUID categoryId, long amountMinor, String currency, List<Integer> thresholds, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.categoryId = categoryId;
        this.period = "MONTHLY";
        this.currency = currency;
        this.createdAt = now;
        update(amountMinor, thresholds, now);
    }

    void update(long amountMinor, List<Integer> thresholds, Instant now) {
        this.amountMinor = amountMinor;
        this.alertThresholds = thresholds.stream().map(String::valueOf).collect(Collectors.joining(","));
        this.updatedAt = now;
    }

    void addAmount(long more, Instant now) {
        this.amountMinor = Math.addExact(amountMinor, more);
        this.updatedAt = now;
    }

    void moveTo(UUID categoryId, Instant now) {
        this.categoryId = categoryId;
        this.updatedAt = now;
    }

    boolean isOverall() {
        return categoryId == null;
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    UUID getCategoryId() {
        return categoryId;
    }

    long getAmountMinor() {
        return amountMinor;
    }

    String getCurrency() {
        return currency;
    }

    List<Integer> getAlertThresholds() {
        return Arrays.stream(alertThresholds.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(Integer::valueOf).toList();
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
