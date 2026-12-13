package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.CurrentUser;
import com.expensetracker.core.shared.Money;
import com.expensetracker.core.transactions.TransactionDtos.ApplyRulesResponse;
import com.expensetracker.core.transactions.TransactionDtos.TransactionPage;
import com.expensetracker.core.transactions.TransactionDtos.TransactionRequest;
import com.expensetracker.core.transactions.TransactionDtos.TransactionResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
class TransactionController {

    private final TransactionService service;
    private final CategoryDirectory categories;
    private final TransactionExport export;

    TransactionController(TransactionService service, CategoryDirectory categories, TransactionExport export) {
        this.service = service;
        this.categories = categories;
        this.export = export;
    }

    /**
     * Lists transactions newest first. Filtering by a parent category includes its subcategories;
     * {@code uncategorized=true} adds transactions without a category. Amounts are decimal strings.
     */
    @GetMapping
    TransactionPage list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<UUID> categoryId,
            @RequestParam(defaultValue = "false") boolean uncategorized,
            @RequestParam(required = false) Transaction.Direction direction,
            @RequestParam(required = false) Transaction.PaymentMethod paymentMethod,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String minAmount,
            @RequestParam(required = false) String maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(defaultValue = "date_desc") String sort) {
        UUID userId = CurrentUser.id(jwt);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RANGE", "'from' must not be after 'to'.");
        }
        Set<UUID> categoryIds = categoryId == null || categoryId.isEmpty()
                ? Set.of()
                : categories.withSubcategories(userId, categoryId);
        TransactionFilter filter = new TransactionFilter(userId, from, to, categoryIds, uncategorized, direction,
                paymentMethod, q, minor(minAmount), minor(maxAmount));
        return service.list(filter, page, size, sort);
    }

    /** All transactions (or those between {@code from} and {@code to}) as a CSV download. */
    @GetMapping(value = "/export.csv", produces = "text/csv")
    void exportCsv(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"transactions.csv\"");
        response.setHeader("Cache-Control", "no-store");
        // A byte order mark so Excel reads ₹ and other non-ASCII text as UTF-8.
        response.getWriter().write('\uFEFF');
        export.writeCsv(CurrentUser.id(jwt), from, to, response.getWriter());
    }

    @GetMapping("/{id}")
    TransactionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(CurrentUser.id(jwt), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TransactionResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TransactionRequest request) {
        return service.create(CurrentUser.id(jwt), request);
    }

    @PutMapping("/{id}")
    TransactionResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody TransactionRequest request) {
        return service.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/restore")
    TransactionResponse restore(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.restore(CurrentUser.id(jwt), id);
    }

    /** Runs the merchant rules over existing transactions, by default only the uncategorized ones. */
    @PostMapping("/apply-rules")
    ApplyRulesResponse applyRules(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "true") boolean onlyUncategorized) {
        return new ApplyRulesResponse(service.applyRules(CurrentUser.id(jwt), onlyUncategorized));
    }

    private static Long minor(String amount) {
        if (amount == null || amount.isBlank()) {
            return null;
        }
        try {
            return Money.parse(amount, Money.INR).minorUnits();
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount filter is not valid: " + amount);
        }
    }
}
