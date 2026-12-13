package com.expensetracker.core.transactions;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "transactions")
class Transaction {

    enum Direction {
        DEBIT,
        CREDIT
    }

    enum PaymentMethod {
        UPI,
        CARD,
        CASH,
        NET_BANKING,
        WALLET,
        OTHER
    }

    enum Source {
        MANUAL,
        IMPORT,
        RECURRING
    }

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false)
    private String currency;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    private String merchant;

    private String note;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Transaction() {
    }

    Transaction(UUID userId, Source source, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.source = source;
        this.createdAt = now;
        this.updatedAt = now;
    }

    void apply(Direction direction, long amountMinor, String currency, LocalDate occurredOn, String merchant,
            String note, UUID categoryId, PaymentMethod paymentMethod, Instant now) {
        this.direction = direction;
        this.amountMinor = amountMinor;
        this.currency = currency;
        this.occurredOn = occurredOn;
        this.merchant = merchant;
        this.note = note;
        this.categoryId = categoryId;
        this.paymentMethod = paymentMethod;
        this.updatedAt = now;
    }

    void categorize(UUID categoryId, Instant now) {
        this.categoryId = categoryId;
        this.updatedAt = now;
    }

    void delete(Instant now) {
        this.deletedAt = now;
        this.updatedAt = now;
    }

    void restore(Instant now) {
        this.deletedAt = null;
        this.updatedAt = now;
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    Direction getDirection() {
        return direction;
    }

    long getAmountMinor() {
        return amountMinor;
    }

    String getCurrency() {
        return currency;
    }

    LocalDate getOccurredOn() {
        return occurredOn;
    }

    String getMerchant() {
        return merchant;
    }

    String getNote() {
        return note;
    }

    UUID getCategoryId() {
        return categoryId;
    }

    PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    Source getSource() {
        return source;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    boolean isDeleted() {
        return deletedAt != null;
    }
}
