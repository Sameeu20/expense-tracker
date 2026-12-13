package com.expensetracker.core.imports;

import static com.expensetracker.core.support.TestData.byName;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import com.expensetracker.core.imports.IntelClient.Checks;
import com.expensetracker.core.imports.IntelClient.ParsedRow;
import com.expensetracker.core.imports.IntelClient.ParsedStatement;
import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** The intel service is stubbed here; its own tests cover reading real PDF layouts. */
class ImportIntegrationTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    @MockitoBean
    IntelClient intel;

    ApiClient api;
    String token;
    List<Map<String, Object>> categories;
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        token = api.newUser();
        categories = api.getList("/api/v1/categories", token);
    }

    @Test
    void uploadReviewAndConfirm() {
        // Already added by hand: the statement's matching row should come back unticked.
        api.post("/api/v1/transactions", Map.of("direction", "DEBIT", "amount", "450", "currency", "INR",
                "occurredOn", today.toString(), "merchant", "Swiggy", "paymentMethod", "UPI"), token);
        statement(List.of(
                row(today, "UPI-SWIGGY-swiggy@icici", "Swiggy", 450_00, "DEBIT", "Food delivery"),
                row(today, "POS DMART AVENUE", "Dmart Avenue", 1_200_50, "DEBIT", "Groceries"),
                row(today, "NEFT CR-ACME-SALARY", "Acme Corp", 85_000_00, "CREDIT", "Salary"),
                row(today, "BIL/ONL/NETFLIX", "Netflix", 649_00, "DEBIT", "Groceries")));

        Response uploaded = upload("hdfc.pdf", Map.of());
        assertThat(uploaded.status().value()).as(uploaded.body().toString()).isEqualTo(201);
        assertThat(uploaded.body()).containsEntry("status", "PENDING").containsEntry("bank", "HDFC Bank")
                .containsEntry("reconciled", true).containsEntry("openingBalance", "25000.00");
        assertThat(uploaded.map("counts")).containsEntry("rows", 4).containsEntry("duplicates", 1)
                .containsEntry("included", 3);
        List<Map<String, Object>> rows = uploaded.list("rows");
        assertThat(rows.get(0)).containsEntry("duplicate", true).containsEntry("included", false);
        assertThat(category(rows.get(1))).isEqualTo("Groceries");
        assertThat(category(rows.get(2))).isEqualTo("Salary");

        // Fix the wrong suggestion for Netflix before confirming.
        Object subscriptions = byName(categories, "Subscriptions").get("id");
        String id = uploaded.string("id");
        Response confirmed = api.post("/api/v1/imports/" + id + "/confirm", Map.of("rows", List.of(
                Map.of("id", rows.get(3).get("id"), "categoryId", subscriptions))), token);
        assertThat(confirmed.body()).containsEntry("imported", 3).containsEntry("skipped", 1);

        Response list = api.get("/api/v1/transactions?size=50", token);
        assertThat(list.list("items")).hasSize(4);
        assertThat(list.list("items")).filteredOn(t -> "IMPORT".equals(t.get("source"))).hasSize(3)
                .anySatisfy(t -> {
                    assertThat(t).containsEntry("merchant", "Netflix").containsEntry("note", "BIL/ONL/NETFLIX");
                    assertThat(((Map<?, ?>) t.get("category")).get("name")).isEqualTo("Subscriptions");
                });

        // Done: rows are gone, it can't be confirmed again, and the same file is flagged next time.
        Response after = api.get("/api/v1/imports/" + id, token);
        assertThat(after.body()).containsEntry("status", "CONFIRMED").containsEntry("importedCount", 3);
        assertThat(after.list("rows")).isEmpty();
        assertThat(api.post("/api/v1/imports/" + id + "/confirm", null, token).string("code"))
                .isEqualTo("IMPORT_CLOSED");
        Response again = upload("hdfc.pdf", Map.of());
        assertThat(((List<?>) again.body().get("warnings")).getFirst().toString()).startsWith("You already imported this file");
        assertThat(again.map("counts")).containsEntry("duplicates", 4).containsEntry("included", 0);
        assertThat(api.getList("/api/v1/imports", token)).hasSize(2);
    }

    @Test
    void readerErrorsKeepTheirCode() {
        when(intel.parse(any(), anyString(), isNull(), anyList()))
                .thenThrow(new IntelClient.StatementRejected("PASSWORD_REQUIRED", "This statement is locked."));
        Response response = upload("locked.pdf", Map.of());
        assertThat(response.status().value()).isEqualTo(400);
        assertThat(response.string("code")).isEqualTo("PASSWORD_REQUIRED");
    }

    @Test
    void discardAndOtherUsersCannotSeeIt() {
        statement(List.of(row(today, "UPI-ZOMATO", "Zomato", 300_00, "DEBIT", "Food delivery")));
        String id = upload("s.pdf", Map.of()).string("id");

        String stranger = api.newUser();
        assertThat(api.get("/api/v1/imports/" + id, stranger).status().value()).isEqualTo(404);

        assertThat(api.delete("/api/v1/imports/" + id, token).status().value()).isEqualTo(204);
        assertThat(api.post("/api/v1/imports/" + id + "/confirm", null, token).string("code"))
                .isEqualTo("IMPORT_CLOSED");
        assertThat(api.getList("/api/v1/imports", token)).isEmpty();
    }

    @Test
    void insightsSendTopLevelCategoriesToTheIntelService() {
        api.post("/api/v1/transactions", Map.of("direction", "DEBIT", "amount", "300", "currency", "INR",
                "occurredOn", today.toString(), "merchant", "Swiggy", "paymentMethod", "UPI",
                "categoryId", byName(categories, "Food delivery").get("id")), token);
        when(intel.patterns(eq("INR"), anyList())).thenAnswer(call -> {
            List<IntelClient.PatternLine> lines = call.getArgument(1);
            return Map.of("total_spent_minor", lines.getFirst().amountMinor(), "category",
                    lines.getFirst().category());
        });
        Response insights = api.get("/api/v1/insights", token);
        assertThat(insights.body()).containsEntry("total_spent_minor", 30000).containsEntry("category",
                "Food & dining");
    }

    private Response upload(String name, Map<String, String> fields) {
        return api.upload("/api/v1/imports", name, "%PDF-1.7 fake".getBytes(StandardCharsets.UTF_8), fields, token);
    }

    private void statement(List<ParsedRow> rows) {
        when(intel.parse(any(), anyString(), isNull(), anyList())).thenReturn(new ParsedStatement("HDFC Bank",
                "XXXX6789", "INR", today.minusDays(30), today, 25_000_00L, 25_000_00L, 0, 0, rows,
                new Checks(true, 0L, 0, 0), List.of()));
    }

    private static ParsedRow row(LocalDate day, String description, String merchant, long minor, String direction,
            String category) {
        return new ParsedRow(day, description, merchant, minor, direction, null, "UPI", category, 1.0, List.of());
    }

    private static Object category(Map<String, Object> row) {
        return row.get("category") == null ? null : ((Map<?, ?>) row.get("category")).get("name");
    }
}
