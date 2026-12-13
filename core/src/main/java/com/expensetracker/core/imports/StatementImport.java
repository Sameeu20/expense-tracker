package com.expensetracker.core.imports;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "statement_imports")
class StatementImport {

    enum Status {
        PENDING,
        CONFIRMED,
        DISCARDED
    }

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_sha256", nullable = false)
    private String fileSha256;

    private String bank;

    @Column(name = "account_masked")
    private String accountMasked;

    @Column(nullable = false)
    private String currency;

    @Column(name = "period_from")
    private LocalDate periodFrom;

    @Column(name = "period_to")
    private LocalDate periodTo;

    @Column(name = "opening_balance_minor")
    private Long openingBalanceMinor;

    @Column(name = "closing_balance_minor")
    private Long closingBalanceMinor;

    private Boolean reconciled;

    @Column(name = "difference_minor")
    private Long differenceMinor;

    @Column(nullable = false)
    private String warnings;

    @Column(name = "imported_count", nullable = false)
    private int importedCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @OneToMany(mappedBy = "statementImport", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<ImportRow> rows = new ArrayList<>();

    protected StatementImport() {
    }

    StatementImport(UUID userId, String fileName, String fileSha256, String currency, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.status = Status.PENDING;
        this.fileName = fileName;
        this.fileSha256 = fileSha256;
        this.currency = currency;
        this.warnings = "";
        this.createdAt = now;
    }

    void describe(String bank, String accountMasked, LocalDate periodFrom, LocalDate periodTo, Long opening,
            Long closing, Boolean reconciled, Long differenceMinor, List<String> warnings) {
        this.bank = bank;
        this.accountMasked = accountMasked;
        this.periodFrom = periodFrom;
        this.periodTo = periodTo;
        this.openingBalanceMinor = opening;
        this.closingBalanceMinor = closing;
        this.reconciled = reconciled;
        this.differenceMinor = differenceMinor;
        this.warnings = String.join("\n", warnings);
    }

    void add(ImportRow row) {
        rows.add(row);
    }

    void confirm(int count, Instant now) {
        this.status = Status.CONFIRMED;
        this.importedCount = count;
        this.confirmedAt = now;
        // The rows were only kept for review; the transactions now hold the data.
        this.rows.clear();
    }

    void discard() {
        this.status = Status.DISCARDED;
        this.rows.clear();
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    Status getStatus() {
        return status;
    }

    String getFileName() {
        return fileName;
    }

    String getBank() {
        return bank;
    }

    String getAccountMasked() {
        return accountMasked;
    }

    String getCurrency() {
        return currency;
    }

    LocalDate getPeriodFrom() {
        return periodFrom;
    }

    LocalDate getPeriodTo() {
        return periodTo;
    }

    Long getOpeningBalanceMinor() {
        return openingBalanceMinor;
    }

    Long getClosingBalanceMinor() {
        return closingBalanceMinor;
    }

    Boolean getReconciled() {
        return reconciled;
    }

    Long getDifferenceMinor() {
        return differenceMinor;
    }

    List<String> getWarnings() {
        return warnings.isEmpty() ? List.of() : List.of(warnings.split("\n"));
    }

    int getImportedCount() {
        return importedCount;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getConfirmedAt() {
        return confirmedAt;
    }

    List<ImportRow> getRows() {
        return rows;
    }
}
