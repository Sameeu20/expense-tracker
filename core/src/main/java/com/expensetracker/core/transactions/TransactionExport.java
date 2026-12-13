package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.shared.Money;
import java.io.IOException;
import java.io.Writer;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes the user's transactions as CSV (RFC 4180), oldest first, ready for a spreadsheet. */
@Service
class TransactionExport {

    static final String HEADER = "Date,Type,Amount,Currency,Merchant,Category,Subcategory,Payment method,Note,Source";

    private final TransactionRepository transactions;
    private final CategoryDirectory categories;

    TransactionExport(TransactionRepository transactions, CategoryDirectory categories) {
        this.transactions = transactions;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    void writeCsv(UUID userId, LocalDate from, LocalDate to, Writer out) throws IOException {
        Map<UUID, CategoryRef> refs = categories.all(userId);
        Specification<Transaction> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("userId"), userId),
                cb.isNull(root.get("deletedAt")),
                from == null ? cb.conjunction() : cb.greaterThanOrEqualTo(root.get("occurredOn"), from),
                to == null ? cb.conjunction() : cb.lessThanOrEqualTo(root.get("occurredOn"), to));
        out.write(HEADER);
        out.write("\r\n");
        for (Transaction t : transactions.findAll(spec, Sort.by("occurredOn", "createdAt"))) {
            CategoryRef category = t.getCategoryId() == null ? null : refs.get(t.getCategoryId());
            CategoryRef parent = category == null || category.parentId() == null ? null : refs.get(category.parentId());
            String top = parent != null ? parent.name() : category == null ? "" : category.name();
            String sub = parent != null ? category.name() : "";
            String amount = Money.ofMinor(t.getAmountMinor(), Currency.getInstance(t.getCurrency()))
                    .toDecimal().toPlainString();
            row(out, t.getOccurredOn().toString(),
                    t.getDirection() == Transaction.Direction.DEBIT ? "Expense" : "Income",
                    amount, t.getCurrency(), t.getMerchant(), top, sub, t.getPaymentMethod().name(), t.getNote(),
                    t.getSource().name());
        }
    }

    private static void row(Writer out, String... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                out.write(',');
            }
            out.write(cell(cells[i]));
        }
        out.write("\r\n");
    }

    /** Quotes when needed, and defuses text a spreadsheet would run as a formula. */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String text = value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 && !text.matches("-?\\d+(\\.\\d+)?")) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
