package com.expensetracker.core.imports;

import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.shared.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ImportDtos {

    private ImportDtos() {
    }

    record CategorySummary(UUID id, String name, String colour) {
    }

    record RowResponse(
            UUID id,
            LocalDate occurredOn,
            String description,
            String merchant,
            String direction,
            String amount,
            long amountMinor,
            String balance,
            String paymentMethod,
            CategorySummary category,
            double confidence,
            List<String> issues,
            boolean duplicate,
            boolean included) {

        static RowResponse of(ImportRow row, Currency currency, Map<UUID, CategoryRef> categories) {
            CategoryRef c = row.getCategoryId() == null ? null : categories.get(row.getCategoryId());
            return new RowResponse(row.getId(), row.getOccurredOn(), row.getDescription(), row.getMerchant(),
                    row.getDirection(), decimal(row.getAmountMinor(), currency), row.getAmountMinor(),
                    row.getBalanceMinor() == null ? null : decimal(row.getBalanceMinor(), currency),
                    row.getPaymentMethod(), c == null ? null : new CategorySummary(c.id(), c.name(), c.colour()),
                    Math.round(row.getConfidence() * 100) / 100.0, row.getIssues(), row.isDuplicate(),
                    row.isIncluded());
        }
    }

    record Counts(int rows, int included, int duplicates, int needsReview) {
    }

    record ImportResponse(
            UUID id,
            String status,
            String fileName,
            String bank,
            String accountMasked,
            String currency,
            LocalDate periodFrom,
            LocalDate periodTo,
            String openingBalance,
            String closingBalance,
            String totalDebits,
            String totalCredits,
            Boolean reconciled,
            List<String> warnings,
            Counts counts,
            int importedCount,
            Instant createdAt,
            Instant confirmedAt,
            List<RowResponse> rows) {

        static ImportResponse of(StatementImport i, Map<UUID, CategoryRef> categories, boolean withRows) {
            Currency currency = Currency.getInstance(i.getCurrency());
            List<ImportRow> rows = i.getRows();
            long debits = rows.stream().filter(ImportRow::isDebit).mapToLong(ImportRow::getAmountMinor).sum();
            long credits = rows.stream().filter(r -> !r.isDebit()).mapToLong(ImportRow::getAmountMinor).sum();
            Counts counts = new Counts(rows.size(), (int) rows.stream().filter(ImportRow::isIncluded).count(),
                    (int) rows.stream().filter(ImportRow::isDuplicate).count(),
                    (int) rows.stream().filter(r -> r.getConfidence() < 0.9).count());
            return new ImportResponse(i.getId(), i.getStatus().name(), i.getFileName(), i.getBank(),
                    i.getAccountMasked(), i.getCurrency(), i.getPeriodFrom(), i.getPeriodTo(),
                    decimalOrNull(i.getOpeningBalanceMinor(), currency),
                    decimalOrNull(i.getClosingBalanceMinor(), currency),
                    decimal(debits, currency), decimal(credits, currency), i.getReconciled(), i.getWarnings(),
                    counts, i.getImportedCount(), i.getCreatedAt(), i.getConfirmedAt(),
                    withRows ? rows.stream().map(r -> RowResponse.of(r, currency, categories)).toList() : List.of());
        }
    }

    /** Changes to rows before confirming. Rows not listed keep what the review screen showed. */
    record RowDecision(@NotNull UUID id, Boolean include, UUID categoryId, Boolean clearCategory,
            @Size(max = 120) String merchant) {
    }

    record ConfirmRequest(@Valid @Size(max = 5000) List<RowDecision> rows) {
    }

    record ConfirmResponse(UUID id, int imported, int skipped) {
    }

    static String decimal(long minor, Currency currency) {
        return Money.ofMinor(minor, currency).toDecimal().toPlainString();
    }

    static String decimalOrNull(Long minor, Currency currency) {
        return minor == null ? null : decimal(minor, currency);
    }
}
