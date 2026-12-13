package com.expensetracker.core.reports;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

final class ReportDtos {

    private ReportDtos() {
    }

    /** Spending in one top-level category, with its subcategories; {@code id} null means uncategorized. */
    record CategorySpend(UUID id, String name, String colour, String spent, long spentMinor, int sharePercent,
            List<CategorySpend> children) {
    }

    record DaySpend(LocalDate day, String spent, long spentMinor) {
    }

    record MerchantSpend(String merchant, String spent, long spentMinor, long count) {
    }

    /** Expenses exclude transfers; income excludes transfers too. */
    record Summary(LocalDate from, LocalDate to, String currency, String spent, long spentMinor, String received,
            long receivedMinor, long transactionCount, List<CategorySpend> categories, List<DaySpend> daily,
            List<MerchantSpend> topMerchants) {
    }

    record MonthTotals(LocalDate start, LocalDate end, String spent, long spentMinor, String received,
            long receivedMinor) {
    }

    record Monthly(String currency, List<MonthTotals> months) {
    }
}
