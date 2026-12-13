package com.expensetracker.core.budgets;

import com.expensetracker.core.categories.CategoryRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

final class BudgetDtos {

    private BudgetDtos() {
    }

    /** {@code categoryId} null means the overall budget. Thresholds default to 50, 80 and 100. */
    record CreateBudgetRequest(
            UUID categoryId,
            @NotBlank @Pattern(regexp = "\\d{1,10}(\\.\\d{1,2})?", message = "must be a positive amount") String amount,
            @Size(max = 5) List<Integer> alertThresholds) {
    }

    record UpdateBudgetRequest(
            @NotBlank @Pattern(regexp = "\\d{1,10}(\\.\\d{1,2})?", message = "must be a positive amount") String amount,
            @Size(max = 5) List<Integer> alertThresholds) {
    }

    record CategorySummary(UUID id, UUID parentId, String name, String colour, boolean archived) {

        static CategorySummary of(CategoryRef ref) {
            return ref == null ? null
                    : new CategorySummary(ref.id(), ref.parentId(), ref.name(), ref.colour(), ref.archived());
        }
    }

    enum Status {
        ON_TRACK,
        NEAR_LIMIT,
        OVER
    }

    /**
     * One budget in one period. Amounts are decimal strings in the budget's currency; minor-unit twins are for
     * arithmetic. {@code dailyAllowance} is what can still be spent per remaining day, today included.
     */
    record BudgetProgress(
            UUID id,
            CategorySummary category,
            String currency,
            String amount,
            long amountMinor,
            String spent,
            long spentMinor,
            String remaining,
            long remainingMinor,
            int percentUsed,
            String dailyAllowance,
            long dailyAllowanceMinor,
            String expectedByToday,
            Status status,
            List<Integer> alertThresholds) {
    }

    record PeriodInfo(LocalDate start, LocalDate end, int days, int daysLeft, boolean current,
            LocalDate previousStart, LocalDate nextStart) {
    }

    /** All budgets for one period, plus spending that no category budget covers. */
    record BudgetOverview(
            PeriodInfo period,
            String currency,
            BudgetProgress overall,
            List<BudgetProgress> categories,
            String totalSpent,
            long totalSpentMinor,
            String unbudgetedSpent,
            long unbudgetedSpentMinor) {
    }
}
