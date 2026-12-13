package com.expensetracker.core.reports;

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

class ReportIntegrationTest extends IntegrationTestBase {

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
    void summaryRollsUpSubcategoriesAndLeavesOutTransfers() {
        txn("DEBIT", "300", "Swiggy", "Food delivery");
        txn("DEBIT", "200", "swiggy", "Food delivery");
        txn("DEBIT", "400", "Cafe Coffee Day", "Cafes & snacks");
        txn("DEBIT", "1200", "DMart", "Groceries");
        txn("DEBIT", "4000", "HDFC card", "Credit card bill");
        txn("DEBIT", "100", null, null);
        txn("CREDIT", "50000", "Employer", "Salary");

        Response summary = api.get("/api/v1/reports/summary", token);
        assertThat(summary.body()).containsEntry("spent", "2200.00").containsEntry("received", "50000.00")
                .containsEntry("currency", "INR");
        List<Map<String, Object>> byCategory = summary.list("categories");
        assertThat(byCategory).extracting(c -> c.get("name"))
                .containsExactly("Groceries", "Food & dining", "Uncategorized");
        Map<String, Object> food = byCategory.get(1);
        assertThat(food).containsEntry("spent", "900.00").containsEntry("sharePercent", 41);
        assertThat((List<Map<String, Object>>) food.get("children")).extracting(c -> c.get("name"))
                .containsExactly("Food delivery", "Cafes & snacks");

        List<Map<String, Object>> merchants = summary.list("topMerchants");
        assertThat(merchants.getFirst()).containsEntry("spent", "1200.00");
        assertThat(merchants).anySatisfy(m -> assertThat(m).containsEntry("spent", "500.00").containsEntry("count", 2));
        assertThat(merchants).noneSatisfy(m -> assertThat(m.get("merchant")).isEqualTo("HDFC card"));

        List<Map<String, Object>> daily = summary.list("daily");
        assertThat(daily.getLast()).containsEntry("day", today()).containsEntry("spent", "2200.00");
    }

    @Test
    void monthlyTotalsEndWithTheCurrentMonth() {
        txn("DEBIT", "750", "Rent", "Rent");
        Response monthly = api.get("/api/v1/reports/monthly?months=3", token);
        List<Map<String, Object>> months = monthly.list("months");
        assertThat(months).hasSize(3);
        assertThat(months.getLast()).containsEntry("spent", "750.00");
        assertThat(months.getFirst()).containsEntry("spent", "0.00");
        assertThat(api.get("/api/v1/reports/monthly?months=50", token).string("code")).isEqualTo("INVALID_RANGE");
        assertThat(api.get("/api/v1/reports/summary?from=2026-01-10&to=2026-01-01", token).string("code"))
                .isEqualTo("INVALID_RANGE");
    }

    @Test
    void csvExportQuotesAndDefusesFormulas() {
        txn("DEBIT", "1234.5", "Bigbasket, Koramangala", "Groceries");
        txn("DEBIT", "10", "=HYPERLINK(\"x\")", null);
        String csv = api.getText("/api/v1/transactions/export.csv", token);
        String[] lines = csv.replace("﻿", "").split("\r\n");
        assertThat(lines[0]).isEqualTo(
                "Date,Type,Amount,Currency,Merchant,Category,Subcategory,Payment method,Note,Source");
        assertThat(lines[1]).isEqualTo(today() + ",Expense,1234.50,INR,\"Bigbasket, Koramangala\",Groceries,,UPI,,MANUAL");
        assertThat(lines[2]).contains("\"'=HYPERLINK(\"\"x\"\")\"");
    }

    @Test
    void deletingTheAccountRemovesEverything() {
        String email = "delete-" + System.nanoTime() + "@example.com";
        Response signup = api.post("/api/v1/auth/signup", Map.of("email", email, "password", "correct horse battery",
                "displayName", "Leaving"));
        String own = signup.string("accessToken");
        api.post("/api/v1/budgets", Map.of("amount", "1000"), own);
        api.post("/api/v1/transactions", Map.of("direction", "DEBIT", "amount", "10", "currency", "INR",
                "occurredOn", today(), "merchant", "Tea", "paymentMethod", "CASH"), own);

        assertThat(api.post("/api/v1/me/delete", Map.of("password", "wrong password!!"), own).string("code"))
                .isEqualTo("WRONG_PASSWORD");
        assertThat(api.post("/api/v1/me/delete", Map.of("password", "correct horse battery"), own).status().value())
                .isEqualTo(204);

        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", "correct horse battery"))
                .status().value()).isEqualTo(401);
        assertThat(api.get("/api/v1/me", own).status().value()).as("a deleted user's token no longer works").isIn(401, 404);
    }

    private void txn(String direction, String amount, String merchant, String category) {
        Map<String, Object> body = new HashMap<>();
        body.put("direction", direction);
        body.put("amount", amount);
        body.put("currency", "INR");
        body.put("occurredOn", today());
        body.put("merchant", merchant);
        body.put("paymentMethod", "UPI");
        body.put("categoryId", category == null ? null : byName(categories, category).get("id"));
        Response response = api.post("/api/v1/transactions", body, token);
        assertThat(response.status().value()).as(response.body().toString()).isEqualTo(201);
    }

    private static String today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
    }
}
