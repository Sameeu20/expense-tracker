package com.expensetracker.core.budgets;

import static com.expensetracker.core.support.TestData.byName;
import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

class BudgetIntegrationTest extends IntegrationTestBase {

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
    void overviewWithNoBudgets() {
        Response overview = api.get("/api/v1/budgets", token);
        assertThat(overview.status().value()).isEqualTo(200);
        assertThat(overview.body().get("overall")).isNull();
        assertThat(overview.list("categories")).isEmpty();
        assertThat(overview.body()).containsEntry("currency", "INR").containsEntry("totalSpent", "0.00");
        LocalDate today = today();
        assertThat(overview.map("period")).containsEntry("start", today.withDayOfMonth(1).toString())
                .containsEntry("current", true);
    }

    @Test
    void progressCountsSubcategoriesAndLeavesOutTransfersAndIncome() {
        Response overall = api.post("/api/v1/budgets", Map.of("amount", "10000"), token);
        assertThat(overall.status().value()).isEqualTo(201);
        assertThat(overall.body()).containsEntry("spent", "0.00").containsEntry("status", "ON_TRACK");
        assertThat(api.post("/api/v1/budgets", Map.of("categoryId", id("Food & dining"), "amount", "2500"), token)
                .status().value()).isEqualTo(201);

        spend("2000", "Restaurants");
        spend("500", "Groceries");
        spend("100", null);
        spend("1000", "Credit card bill");
        api.post("/api/v1/transactions", txn("CREDIT", "50000", "Salary"), token);

        Response overview = api.get("/api/v1/budgets", token);
        assertThat(overview.map("overall")).containsEntry("spent", "2600.00")
                .containsEntry("remaining", "7400.00")
                .containsEntry("percentUsed", 26);
        Map<String, Object> food = overview.list("categories").getFirst();
        assertThat((Map<String, Object>) food.get("category")).containsEntry("name", "Food & dining");
        assertThat(food).containsEntry("spent", "2000.00").containsEntry("percentUsed", 80)
                .containsEntry("status", "NEAR_LIMIT");
        assertThat(overview.body()).containsEntry("totalSpent", "2600.00").containsEntry("unbudgetedSpent", "600.00");

        long daysLeft = ((Number) overview.map("period").get("daysLeft")).longValue();
        long allowance = ((Number) overview.map("overall").get("dailyAllowanceMinor")).longValue();
        assertThat(allowance).isEqualTo(740000 / daysLeft);
    }

    @Test
    void alertsFireOncePerThreshold() {
        api.post("/api/v1/budgets", Map.of("categoryId", id("Groceries"), "amount", "1000"), token);

        spend("600", "Groceries");
        assertThat(titles()).containsExactly("You've used 50% of your Groceries budget");

        spend("10", "Groceries");
        assertThat(titles()).as("no repeat for the same threshold").hasSize(1);

        spend("300", "Groceries");
        spend("200", "Groceries");
        assertThat(titles()).containsExactly(
                "You've reached your Groceries budget",
                "You've used 80% of your Groceries budget",
                "You've used 50% of your Groceries budget");
        Map<String, Object> latest = api.getList("/api/v1/notifications", token).getFirst();
        assertThat(latest).containsEntry("type", "BUDGET_THRESHOLD").containsEntry("link", "/budgets")
                .containsEntry("read", false);
        assertThat((String) latest.get("body")).isEqualTo("₹1,110 of ₹1,000 spent. That's ₹110 over.");

        assertThat(api.get("/api/v1/notifications/unread-count", token).body()).containsEntry("count", 3);
        api.post("/api/v1/notifications/read-all", null, token);
        assertThat(api.get("/api/v1/notifications/unread-count", token).body()).containsEntry("count", 0);
    }

    @Test
    void oneAlertForTheHighestThresholdWhenSeveralAreCrossedAtOnce() {
        api.post("/api/v1/budgets", Map.of("amount", "1000", "alertThresholds", List.of(100, 50, 80)), token);
        spend("950", null);
        assertThat(titles()).containsExactly("You've used 80% of your monthly budget");
    }

    @Test
    void raisingABudgetReArmsItsAlerts() {
        Response budget = api.post("/api/v1/budgets", Map.of("categoryId", id("Shopping"), "amount", "1000"), token);
        spend("1200", "Clothing");
        assertThat(titles()).hasSize(1);

        Response raised = api.put("/api/v1/budgets/" + budget.string("id"), Map.of("amount", "5000"), token);
        assertThat(raised.body()).containsEntry("percentUsed", 24).containsEntry("status", "ON_TRACK");
        assertThat(titles()).as("editing a budget never alerts by itself").hasSize(1);

        spend("1500", "Electronics");
        assertThat(titles()).first().isEqualTo("You've used 50% of your Shopping budget");
    }

    @Test
    void creatingABudgetThatIsAlreadyPastAThresholdDoesNotAlert() {
        spend("900", "Groceries");
        api.post("/api/v1/budgets", Map.of("categoryId", id("Groceries"), "amount", "1000"), token);
        spend("50", "Groceries");
        assertThat(titles()).isEmpty();
    }

    @Test
    void invalidBudgetsAreRejected() {
        assertThat(api.post("/api/v1/budgets", Map.of("amount", "0"), token).string("code"))
                .isEqualTo("INVALID_AMOUNT");
        assertThat(api.post("/api/v1/budgets", Map.of("amount", "-5"), token).string("code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(api.post("/api/v1/budgets", Map.of("categoryId", id("Salary"), "amount", "5"), token)
                .string("code")).isEqualTo("BUDGET_NOT_EXPENSE");
        assertThat(api.post("/api/v1/budgets", Map.of("amount", "5", "alertThresholds", List.of(0)), token)
                .string("code")).isEqualTo("INVALID_THRESHOLDS");

        Response first = api.post("/api/v1/budgets", Map.of("amount", "5000"), token);
        Response duplicate = api.post("/api/v1/budgets", Map.of("amount", "6000"), token);
        assertThat(duplicate.status().value()).isEqualTo(409);
        assertThat(duplicate.string("code")).isEqualTo("BUDGET_EXISTS");

        String other = api.newUser();
        assertThat(api.put("/api/v1/budgets/" + first.string("id"), Map.of("amount", "1"), other).status().value())
                .isEqualTo(404);
        assertThat(api.get("/api/v1/budgets", other).body().get("overall")).isNull();
        assertThat(api.delete("/api/v1/budgets/" + first.string("id"), token).status().value()).isEqualTo(204);
        assertThat(api.get("/api/v1/budgets", token).body().get("overall")).isNull();
    }

    @Test
    void mergingCategoriesCombinesTheirBudgets() {
        api.post("/api/v1/budgets", Map.of("categoryId", id("Cafes & snacks"), "amount", "500"), token);
        api.post("/api/v1/budgets", Map.of("categoryId", id("Restaurants"), "amount", "2000"), token);
        api.post("/api/v1/categories/" + id("Cafes & snacks") + "/merge", Map.of("targetId", id("Restaurants")),
                token);

        List<Map<String, Object>> budgets = api.get("/api/v1/budgets", token).list("categories");
        assertThat(budgets).hasSize(1);
        assertThat(budgets.getFirst()).containsEntry("amount", "2500.00");
    }

    private void spend(String amount, String category) {
        Response response = api.post("/api/v1/transactions", txn("DEBIT", amount, category), token);
        assertThat(response.status().value()).as(response.body().toString()).isEqualTo(201);
    }

    private Map<String, Object> txn(String direction, String amount, String category) {
        Map<String, Object> body = new HashMap<>();
        body.put("direction", direction);
        body.put("amount", amount);
        body.put("currency", "INR");
        body.put("occurredOn", today().toString());
        body.put("merchant", "Test");
        body.put("paymentMethod", "UPI");
        body.put("categoryId", category == null ? null : id(category));
        return body;
    }

    private List<String> titles() {
        return api.getList("/api/v1/notifications", token).stream().map(n -> (String) n.get("title")).toList();
    }

    private Object id(String name) {
        return byName(categories, name).get("id");
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }
}
