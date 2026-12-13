package com.expensetracker.core.imports;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.imports.ImportDtos.ConfirmRequest;
import com.expensetracker.core.imports.ImportDtos.ConfirmResponse;
import com.expensetracker.core.imports.ImportDtos.ImportResponse;
import com.expensetracker.core.imports.ImportDtos.RowDecision;
import com.expensetracker.core.imports.IntelClient.ParsedRow;
import com.expensetracker.core.imports.IntelClient.ParsedStatement;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.NotFoundException;
import com.expensetracker.core.transactions.TransactionImporter;
import com.expensetracker.core.transactions.TransactionImporter.ImportLine;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ImportService {

    static final Duration PENDING_KEPT_FOR = Duration.ofDays(7);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final IntelClient intel;
    private final StatementImportRepository imports;
    private final TransactionImporter transactions;
    private final CategoryDirectory categories;
    private final UserDirectory users;
    private final Clock clock;

    ImportService(IntelClient intel, StatementImportRepository imports, TransactionImporter transactions,
            CategoryDirectory categories, UserDirectory users, Clock clock) {
        this.intel = intel;
        this.imports = imports;
        this.transactions = transactions;
        this.categories = categories;
        this.users = users;
        this.clock = clock;
    }

    /** Reads the PDF (held only in memory) and keeps the rows for review. Nothing is added to transactions yet. */
    @Transactional
    ImportResponse upload(UUID userId, byte[] pdf, String fileName, String password) {
        if (pdf.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Choose a PDF statement to upload.");
        }
        Map<UUID, CategoryRef> all = categories.all(userId);
        List<CategoryRef> usable = all.values().stream().filter(c -> !c.archived()).toList();
        ParsedStatement parsed;
        try {
            parsed = intel.parse(pdf, cleanName(fileName), password,
                    usable.stream().map(CategoryRef::name).distinct().toList());
        } catch (IntelClient.StatementRejected e) {
            HttpStatus status = e.code().equals("PASSWORD_REQUIRED") || e.code().equals("WRONG_PASSWORD")
                    ? HttpStatus.BAD_REQUEST : HttpStatus.UNPROCESSABLE_CONTENT;
            throw new ApiException(status, e.code(), e.getMessage());
        }
        String currency = parsed.currency() == null ? users.settings(userId).baseCurrency().getCurrencyCode()
                : parsed.currency();
        String sha = sha256(pdf);

        StatementImport statement = new StatementImport(userId, cleanName(fileName), sha, currency, clock.instant());
        List<String> warnings = new ArrayList<>(parsed.warnings() == null ? List.of() : parsed.warnings());
        ZoneId zone = users.settings(userId).timeZone();
        imports.findFirstByUserIdAndFileSha256AndStatusOrderByCreatedAtDesc(userId, sha,
                StatementImport.Status.CONFIRMED).ifPresent(earlier -> warnings.add(0,
                "You already imported this file on " + DAY.format(earlier.getConfirmedAt().atZone(zone))
                        + ". Rows that match existing transactions are unticked."));
        statement.describe(parsed.bank(), parsed.accountMasked(), parsed.periodFrom(), parsed.periodTo(),
                parsed.openingBalanceMinor(), parsed.closingBalanceMinor(),
                parsed.checks() == null ? null : parsed.checks().reconciled(),
                parsed.checks() == null ? null : parsed.checks().differenceMinor(), warnings);

        List<ParsedRow> rows = parsed.transactions() == null ? List.of() : parsed.transactions();
        Map<String, Integer> existing = rows.isEmpty() ? Map.of() : transactions.existingCounts(userId, currency,
                rows.stream().map(ParsedRow::occurredOn).min(Comparator.naturalOrder()).orElseThrow(),
                rows.stream().map(ParsedRow::occurredOn).max(Comparator.naturalOrder()).orElseThrow());
        Map<String, Integer> remaining = new java.util.HashMap<>(existing);
        CategoryDirectory.RuleMatcher rules = categories.matcher(userId);
        int position = 0;
        for (ParsedRow row : rows) {
            boolean debit = "DEBIT".equals(row.direction());
            String key = TransactionImporter.key(row.occurredOn(), debit, row.amountMinor());
            int left = remaining.getOrDefault(key, 0);
            boolean duplicate = left > 0;
            if (duplicate) {
                remaining.put(key, left - 1);
            }
            // The user's own merchant rules win over the statement reader's keyword guess.
            UUID categoryId = rules.match(row.merchant(), row.description())
                    .or(() -> byName(usable, row.suggestedCategory(), debit))
                    .orElse(null);
            statement.add(new ImportRow(statement, position++, row.occurredOn(), row.description(), row.merchant(),
                    row.amountMinor(), debit, row.balanceMinor(), row.paymentMethod(), categoryId,
                    row.confidence(), row.issues(), duplicate));
        }
        imports.save(statement);
        return ImportResponse.of(statement, all, true);
    }

    @Transactional(readOnly = true)
    ImportResponse get(UUID userId, UUID id) {
        return ImportResponse.of(require(userId, id), categories.all(userId), true);
    }

    @Transactional(readOnly = true)
    List<ImportResponse> recent(UUID userId) {
        Map<UUID, CategoryRef> all = categories.all(userId);
        return imports.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 20)).stream()
                .filter(i -> i.getStatus() != StatementImport.Status.DISCARDED)
                .map(i -> ImportResponse.of(i, all, false))
                .toList();
    }

    @Transactional
    ConfirmResponse confirm(UUID userId, UUID id, ConfirmRequest request) {
        StatementImport statement = requirePending(userId, id);
        Map<UUID, RowDecision> decisions = request == null || request.rows() == null ? Map.of()
                : request.rows().stream().collect(Collectors.toMap(RowDecision::id, d -> d, (a, b) -> b));
        Map<UUID, CategoryRef> all = categories.all(userId);
        List<ImportLine> lines = new ArrayList<>();
        int skipped = 0;
        for (ImportRow row : statement.getRows()) {
            RowDecision decision = decisions.get(row.getId());
            if (decision != null) {
                boolean clear = Boolean.TRUE.equals(decision.clearCategory());
                if (decision.categoryId() != null && !all.containsKey(decision.categoryId())) {
                    throw new NotFoundException("Category");
                }
                row.decide(decision.include(), clear ? null : decision.categoryId(),
                        clear || decision.categoryId() != null, decision.merchant());
            }
            if (!row.isIncluded()) {
                skipped++;
                continue;
            }
            lines.add(new ImportLine(row.getOccurredOn(), row.isDebit(), row.getAmountMinor(), row.getMerchant(),
                    row.getDescription(), row.getCategoryId(), row.getPaymentMethod()));
        }
        int imported = transactions.importAll(userId, statement.getCurrency(), lines);
        statement.confirm(imported, clock.instant());
        return new ConfirmResponse(statement.getId(), imported, skipped);
    }

    @Transactional
    void discard(UUID userId, UUID id) {
        requirePending(userId, id).discard();
    }

    @Scheduled(fixedDelayString = "PT6H", initialDelayString = "PT5M")
    @Transactional
    void dropAbandonedReviews() {
        imports.deletePendingBefore(clock.instant().minus(PENDING_KEPT_FOR));
    }

    private StatementImport require(UUID userId, UUID id) {
        return imports.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Import"));
    }

    private StatementImport requirePending(UUID userId, UUID id) {
        StatementImport statement = require(userId, id);
        if (statement.getStatus() != StatementImport.Status.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "IMPORT_CLOSED",
                    statement.getStatus() == StatementImport.Status.CONFIRMED
                            ? "This statement was already imported."
                            : "This import was discarded. Upload the statement again.");
        }
        return statement;
    }

    /** The category named by the statement reader, if the user has one by that name that fits the direction. */
    private static Optional<UUID> byName(List<CategoryRef> usable, String name, boolean debit) {
        if (name == null) {
            return Optional.empty();
        }
        return usable.stream()
                .filter(c -> c.name().equalsIgnoreCase(name))
                .filter(c -> debit ? c.kind() != CategoryKind.INCOME : c.kind() != CategoryKind.EXPENSE)
                .map(CategoryRef::id)
                .findFirst();
    }

    private static String cleanName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        String base = fileName.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).strip();
        return base.length() > 200 ? base.substring(0, 200) : base;
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
