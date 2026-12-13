package com.expensetracker.core.categories;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** "If the merchant contains Swiggy, use Food delivery". Applied before any automatic categorization. */
@Entity
@Table(name = "category_rules")
class CategoryRule {

    enum MatchField {
        MERCHANT,
        NOTE
    }

    enum Operator {
        CONTAINS,
        EQUALS,
        STARTS_WITH
    }

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_field", nullable = false)
    private MatchField matchField;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Operator operator;

    @Column(nullable = false)
    private String pattern;

    @Column(nullable = false)
    private int priority;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CategoryRule() {
    }

    CategoryRule(UUID userId, UUID categoryId, MatchField matchField, Operator operator, String pattern,
            int priority, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.categoryId = categoryId;
        this.matchField = matchField;
        this.operator = operator;
        this.pattern = pattern;
        this.priority = priority;
        this.createdAt = now;
    }

    /** Case-insensitive match with surrounding whitespace ignored. */
    boolean matches(String merchant, String note) {
        String value = matchField == MatchField.MERCHANT ? merchant : note;
        if (value == null || value.isBlank()) {
            return false;
        }
        String text = value.trim().toLowerCase(Locale.ROOT);
        String needle = pattern.trim().toLowerCase(Locale.ROOT);
        return switch (operator) {
            case CONTAINS -> text.contains(needle);
            case EQUALS -> text.equals(needle);
            case STARTS_WITH -> text.startsWith(needle);
        };
    }

    UUID getId() {
        return id;
    }

    UUID getCategoryId() {
        return categoryId;
    }

    MatchField getMatchField() {
        return matchField;
    }

    Operator getOperator() {
        return operator;
    }

    String getPattern() {
        return pattern;
    }

    int getPriority() {
        return priority;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    void moveTo(UUID categoryId) {
        this.categoryId = categoryId;
    }
}
