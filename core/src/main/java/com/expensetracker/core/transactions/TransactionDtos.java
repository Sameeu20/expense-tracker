package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.shared.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

final class TransactionDtos {

    private TransactionDtos() {
    }

    /**
     * {@code amount} is a positive decimal string such as "1234.50" so no precision is lost in JSON.
     * Leave {@code categoryId} empty to let the user's merchant rules pick one.
     */
    record TransactionRequest(
            @NotBlank @Pattern(regexp = "^\\d{1,13}(\\.\\d{1,2})?$", message = "must be a positive amount like 250 or 1234.50")
            String amount,
            @NotNull Transaction.Direction direction,
            @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter currency code") String currency,
            @NotNull LocalDate occurredOn,
            @Size(max = 120) String merchant,
            @Size(max = 500) String note,
            UUID categoryId,
            Transaction.PaymentMethod paymentMethod) {

        Money money() {
            return Money.parse(amount, Currency.getInstance(currency == null ? "INR" : currency));
        }
    }

    record CategorySummary(UUID id, String name, String colour, UUID parentId) {

        static CategorySummary of(CategoryRef ref) {
            return ref == null ? null : new CategorySummary(ref.id(), ref.name(), ref.colour(), ref.parentId());
        }
    }

    record TransactionResponse(
            UUID id,
            Transaction.Direction direction,
            String amount,
            long amountMinor,
            String currency,
            LocalDate occurredOn,
            String merchant,
            String note,
            CategorySummary category,
            Transaction.PaymentMethod paymentMethod,
            Transaction.Source source,
            Instant createdAt) {

        static TransactionResponse of(Transaction t, CategoryRef category) {
            Money money = Money.ofMinor(t.getAmountMinor(), Currency.getInstance(t.getCurrency()));
            return new TransactionResponse(t.getId(), t.getDirection(), money.toDecimal().toPlainString(),
                    t.getAmountMinor(), t.getCurrency(), t.getOccurredOn(), t.getMerchant(), t.getNote(),
                    CategorySummary.of(category), t.getPaymentMethod(), t.getSource(), t.getCreatedAt());
        }
    }

    /** Totals in one currency over every transaction matching the filter, not just the current page. */
    record Totals(String currency, String spent, String received, long spentMinor, long receivedMinor, long count) {
    }

    record TransactionPage(
            List<TransactionResponse> items, int page, int size, long totalItems, int totalPages,
            List<Totals> totals) {
    }

    record ApplyRulesResponse(int updated) {
    }
}
