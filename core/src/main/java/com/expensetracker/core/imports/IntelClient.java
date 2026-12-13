package com.expensetracker.core.imports;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** The Python intel service: reads statement PDFs and finds spending patterns. */
interface IntelClient {

    ParsedStatement parse(byte[] pdf, String fileName, String password, List<String> categoryNames);

    /** Spending patterns as the intel service returns them, passed through to the client unchanged. */
    Map<String, Object> patterns(String currency, List<PatternLine> transactions);

    record PatternLine(LocalDate occurredOn, String merchant, long amountMinor, String direction, String category) {
    }

    record ParsedStatement(
            String bank,
            String accountMasked,
            String currency,
            LocalDate periodFrom,
            LocalDate periodTo,
            Long openingBalanceMinor,
            Long closingBalanceMinor,
            long totalDebitsMinor,
            long totalCreditsMinor,
            List<ParsedRow> transactions,
            Checks checks,
            List<String> warnings) {
    }

    record ParsedRow(
            LocalDate occurredOn,
            String description,
            String merchant,
            long amountMinor,
            String direction,
            Long balanceMinor,
            String paymentMethod,
            String suggestedCategory,
            double confidence,
            List<String> issues) {
    }

    record Checks(Boolean reconciled, Long differenceMinor, int runningBalanceBreaks, int rowsNeedingReview) {
    }

    /** The intel service could not read the statement; {@code code} is its error code, such as SCANNED_PDF. */
    final class StatementRejected extends RuntimeException {

        private final String code;

        StatementRejected(String code, String message) {
            super(message);
            this.code = code;
        }

        String code() {
            return code;
        }
    }
}
