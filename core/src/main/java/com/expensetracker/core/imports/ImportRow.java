package com.expensetracker.core.imports;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** One row read from a statement, waiting for the user to review it. */
@Entity
@Table(name = "statement_import_rows")
class ImportRow {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "import_id")
    private StatementImport statementImport;

    @Column(nullable = false)
    private int position;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(nullable = false)
    private String description;

    private String merchant;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false)
    private String direction;

    @Column(name = "balance_minor")
    private Long balanceMinor;

    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(nullable = false)
    private float confidence;

    @Column(nullable = false)
    private String issues;

    @Column(nullable = false)
    private boolean duplicate;

    @Column(nullable = false)
    private boolean included;

    protected ImportRow() {
    }

    ImportRow(StatementImport statementImport, int position, LocalDate occurredOn, String description,
            String merchant, long amountMinor, boolean debit, Long balanceMinor, String paymentMethod,
            UUID categoryId, double confidence, List<String> issues, boolean duplicate) {
        this.id = UUID.randomUUID();
        this.statementImport = statementImport;
        this.position = position;
        this.occurredOn = occurredOn;
        this.description = description.length() > 500 ? description.substring(0, 500) : description;
        this.merchant = merchant == null || merchant.length() <= 120 ? merchant : merchant.substring(0, 120);
        this.amountMinor = amountMinor;
        this.direction = debit ? "DEBIT" : "CREDIT";
        this.balanceMinor = balanceMinor;
        this.paymentMethod = paymentMethod == null ? "OTHER" : paymentMethod;
        this.categoryId = categoryId;
        this.confidence = (float) confidence;
        this.issues = issues == null ? "" : String.join("\n", issues);
        this.duplicate = duplicate;
        // Likely duplicates start unticked, so confirming never adds the same payment twice by default.
        this.included = !duplicate;
    }

    void decide(Boolean include, UUID categoryId, boolean categoryGiven, String merchant) {
        if (include != null) {
            this.included = include;
        }
        if (categoryGiven) {
            this.categoryId = categoryId;
        }
        if (merchant != null) {
            String trimmed = merchant.strip();
            this.merchant = trimmed.isEmpty() ? null : trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
        }
    }

    UUID getId() {
        return id;
    }

    int getPosition() {
        return position;
    }

    LocalDate getOccurredOn() {
        return occurredOn;
    }

    String getDescription() {
        return description;
    }

    String getMerchant() {
        return merchant;
    }

    long getAmountMinor() {
        return amountMinor;
    }

    boolean isDebit() {
        return "DEBIT".equals(direction);
    }

    String getDirection() {
        return direction;
    }

    Long getBalanceMinor() {
        return balanceMinor;
    }

    String getPaymentMethod() {
        return paymentMethod;
    }

    UUID getCategoryId() {
        return categoryId;
    }

    float getConfidence() {
        return confidence;
    }

    List<String> getIssues() {
        return issues.isEmpty() ? List.of() : List.of(issues.split("\n"));
    }

    boolean isDuplicate() {
        return duplicate;
    }

    boolean isIncluded() {
        return included;
    }
}
