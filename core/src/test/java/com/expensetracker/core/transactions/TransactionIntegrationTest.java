package com.expensetracker.core.transactions;

import static com.expensetracker.core.support.TestData.byName;
import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

class TransactionIntegrationTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    ApiClient api;
    String token;
    List<Map<String, Object>> categories;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        token = api.newUser();
        categories = api.getList("/api/v1/categories", token);
    }

    @Test
    void createReadUpdateAndDeleteWithUndo() {
        Response created = api.post("/api/v1/transactions",
                txn("DEBIT", "1234.50", "2026-12-01", "Big Bazaar", id("Groceries")), token);
        assertThat(created.status().value()).isEqualTo(201);
        assertThat(created.body()).containsEntry("amount", "1234.50")
                .containsEntry("amountMinor", 123450)
                .containsEntry("currency", "INR")
                .containsEntry("source", "MANUAL")
                .containsEntry("paymentMethod", "UPI");
        assertThat(created.map("category")).containsEntry("name", "Groceries");
        String path = "/api/v1/transactions/" + created.string("id");

        Response updated = api.put(path, txn("DEBIT", "99", "2026-12-02", "DMart", id("Groceries")), token);
        assertThat(updated.body()).containsEntry("amount", "99.00").containsEntry("merchant", "DMart");

        assertThat(api.delete(path, token).status().value()).isEqualTo(204);
        assertThat(api.get(path, token).status().value()).isEqualTo(404);

        Response restored = api.post(path + "/restore", null, token);
        assertThat(restored.status().value()).isEqualTo(200);
        assertThat(api.get(path, token).status().value()).isEqualTo(200);
    }

    @Test
    void transactionsAreInvisibleToOtherUsers() {
        Response created = api.post("/api/v1/transactions", txn("DEBIT", "50", today(), "Tea", null), token);
        String other = api.newUser();

        assertThat(api.get("/api/v1/transactions/" + created.string("id"), other).status().value()).isEqualTo(404);
        assertThat(api.get("/api/v1/transactions", other).list("items")).isEmpty();
        assertThat(api.post("/api/v1/transactions", txn("DEBIT", "50", today(), "Tea", id("Groceries")), other)
                .string("code"))
                .as("another user's category id is rejected")
                .isEqualTo("UNKNOWN_CATEGORY");
    }

    @Test
    void invalidInputIsRejected() {
        assertThat(api.post("/api/v1/transactions", txn("DEBIT", "-5", today(), "X", null), token)
                .string("code")).isEqualTo("VALIDATION_FAILED");
        assertThat(api.post("/api/v1/transactions", txn("DEBIT", "0", today(), "X", null), token)
                .string("code")).isEqualTo("INVALID_AMOUNT");
        assertThat(api.post("/api/v1/transactions", txn("DEBIT", "10.999", today(), "X", null), token)
                .string("code")).isEqualTo("VALIDATION_FAILED");
        assertThat(api.post("/api/v1/transactions",
                txn("DEBIT", "10", LocalDate.now().plusDays(5).toString(), "X", null), token)
                .string("code")).isEqualTo("FUTURE_DATE");
        assertThat(api.post("/api/v1/transactions", txn("DEBIT", "10", today(), "Employer", id("Salary")), token)
                .string("code")).isEqualTo("CATEGORY_KIND_MISMATCH");
    }

    @Test
    void listFiltersByMonthCategoryWithSubcategoriesSearchAndReturnsTotals() {
        api.post("/api/v1/transactions", txn("DEBIT", "450", "2026-11-03", "Swiggy", id("Food delivery")), token);
        api.post("/api/v1/transactions", txn("DEBIT", "1200", "2026-11-10", "Barbeque Nation", id("Restaurants")),
                token);
        api.post("/api/v1/transactions", txn("DEBIT", "300", "2026-11-12", "Uber", id("Cab & auto")), token);
        api.post("/api/v1/transactions", txn("CREDIT", "85000", "2026-11-01", "Acme Pvt Ltd", id("Salary")), token);
        api.post("/api/v1/transactions", txn("DEBIT", "999", "2026-10-28", "Swiggy Instamart", id("Groceries")),
                token);

        Response november = api.get("/api/v1/transactions?from=2026-11-01&to=2026-11-30", token);
        assertThat(november.body()).containsEntry("totalItems", 4);
        assertThat(november.list("totals")).singleElement().satisfies(t -> {
            assertThat(t).containsEntry("currency", "INR")
                    .containsEntry("spent", "1950.00")
                    .containsEntry("received", "85000.00")
                    .containsEntry("count", 4);
        });
        assertThat(november.list("items")).extracting(i -> i.get("occurredOn"))
                .containsExactly("2026-11-12", "2026-11-10", "2026-11-03", "2026-11-01");

        Response food = api.get("/api/v1/transactions?categoryId=" + id("Food & dining"), token);
        assertThat(food.list("items")).extracting(i -> i.get("merchant"))
                .containsExactlyInAnyOrder("Swiggy", "Barbeque Nation");

        Response search = api.get("/api/v1/transactions?q=swig", token);
        assertThat(search.list("items")).extracting(i -> i.get("merchant"))
                .containsExactlyInAnyOrder("Swiggy", "Swiggy Instamart");

        Response credits = api.get("/api/v1/transactions?direction=CREDIT", token);
        assertThat(credits.list("items")).singleElement().satisfies(i -> assertThat(i).containsEntry("amount",
                "85000.00"));

        Response bigOnes = api.get("/api/v1/transactions?direction=DEBIT&minAmount=500&sort=amount_desc", token);
        assertThat(bigOnes.list("items")).extracting(i -> i.get("amount")).containsExactly("1200.00", "999.00");

        Response paged = api.get("/api/v1/transactions?size=2&page=1", token);
        assertThat(paged.body()).containsEntry("totalItems", 5).containsEntry("totalPages", 3);
        assertThat(paged.list("items")).hasSize(2);
    }

    @Test
    void merchantRulesCategorizeNewAndExistingTransactions() {
        Response before = api.post("/api/v1/transactions", txn("DEBIT", "250", today(), "ZOMATO ORDER 4411", null),
                token);
        assertThat(before.body().get("category")).isNull();

        Response rule = api.post("/api/v1/category-rules",
                Map.of("categoryId", id("Food delivery"), "pattern", "zomato"), token);
        assertThat(rule.status().value()).isEqualTo(201);
        assertThat(rule.body()).containsEntry("matchField", "MERCHANT").containsEntry("operator", "CONTAINS");

        Response after = api.post("/api/v1/transactions", txn("DEBIT", "320", today(), "Zomato", null), token);
        assertThat(after.map("category")).containsEntry("name", "Food delivery");

        Response explicit = api.post("/api/v1/transactions", txn("DEBIT", "320", today(), "Zomato", id("Restaurants")),
                token);
        assertThat(explicit.map("category")).as("an explicit choice wins over rules")
                .containsEntry("name", "Restaurants");

        Response applied = api.post("/api/v1/transactions/apply-rules", null, token);
        assertThat(applied.body()).containsEntry("updated", 1);
        assertThat(api.get("/api/v1/transactions/" + before.string("id"), token).map("category"))
                .containsEntry("name", "Food delivery");

        Response uncategorized = api.get("/api/v1/transactions?uncategorized=true", token);
        assertThat(uncategorized.list("items")).isEmpty();

        assertThat(api.delete("/api/v1/category-rules/" + rule.string("id"), token).status().value()).isEqualTo(204);
        assertThat(api.getList("/api/v1/category-rules", token)).isEmpty();
    }

    private String id(String categoryName) {
        return (String) byName(categories, categoryName).get("id");
    }

    private static String today() {
        return LocalDate.now().toString();
    }

    private static Map<String, Object> txn(String direction, String amount, String date, String merchant,
            String categoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("direction", direction);
        body.put("amount", amount);
        body.put("currency", "INR");
        body.put("occurredOn", date);
        body.put("merchant", merchant);
        body.put("paymentMethod", "UPI");
        if (categoryId != null) {
            body.put("categoryId", categoryId);
        }
        return body;
    }
}
