package com.expensetracker.core.categories;

import static com.expensetracker.core.support.TestData.byName;
import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

class CategoryIntegrationTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    ApiClient api;
    String token;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        token = api.newUser();
    }

    @Test
    void newAccountsGetTheIndianDefaultTree() {
        List<Map<String, Object>> categories = api.getList("/api/v1/categories", token);

        assertThat(categories).extracting(c -> c.get("name"))
                .contains("Food & dining", "Food delivery", "Groceries", "Mobile & internet", "EMI & loans",
                        "Salary", "Credit card bill");
        Map<String, Object> food = byName(categories, "Food & dining");
        Map<String, Object> delivery = byName(categories, "Food delivery");
        assertThat(food.get("parentId")).isNull();
        assertThat(delivery.get("parentId")).isEqualTo(food.get("id"));
        assertThat(delivery.get("kind")).isEqualTo("EXPENSE");
        assertThat(byName(categories, "Salary").get("kind")).isEqualTo("INCOME");
    }

    @Test
    void usersOnlySeeTheirOwnCategories() {
        String other = api.newUser();
        Response created = api.post("/api/v1/categories", Map.of("name", "Pet care", "kind", "EXPENSE"), token);
        assertThat(created.status().value()).isEqualTo(201);

        assertThat(api.getList("/api/v1/categories", other)).extracting(c -> c.get("name"))
                .doesNotContain("Pet care");
        Response foreignEdit = api.put("/api/v1/categories/" + created.string("id"),
                Map.of("name", "Mine now", "archived", false), other);
        assertThat(foreignEdit.status().value()).isEqualTo(404);
    }

    @Test
    void subcategoriesTakeTheParentsKindAndOnlyOneLevelIsAllowed() {
        Map<String, Object> income = byName(api.getList("/api/v1/categories", token), "Income");
        Response bonus = api.post("/api/v1/categories", Map.of("name", "Bonus", "parentId", income.get("id")), token);
        assertThat(bonus.status().value()).isEqualTo(201);
        assertThat(bonus.string("kind")).isEqualTo("INCOME");

        Response tooDeep = api.post("/api/v1/categories", Map.of("name", "Q4 bonus", "parentId", bonus.string("id")),
                token);
        assertThat(tooDeep.string("code")).isEqualTo("TOO_DEEP");

        Response noKind = api.post("/api/v1/categories", Map.of("name", "Misc"), token);
        assertThat(noKind.string("code")).isEqualTo("KIND_REQUIRED");
    }

    @Test
    void duplicateNamesUnderTheSameParentAreRejected() {
        Response duplicate = api.post("/api/v1/categories", Map.of("name", "groceries", "kind", "EXPENSE"), token);

        assertThat(duplicate.status().value()).isEqualTo(409);
        assertThat(duplicate.string("code")).isEqualTo("NAME_TAKEN");
    }

    @Test
    void archivingAParentArchivesItsChildrenAndFreesTheName() {
        List<Map<String, Object>> categories = api.getList("/api/v1/categories", token);
        Map<String, Object> travel = byName(categories, "Travel");

        Response archived = api.put("/api/v1/categories/" + travel.get("id"),
                Map.of("name", "Travel", "archived", true), token);
        assertThat(archived.body()).containsEntry("archived", true);

        List<Map<String, Object>> after = api.getList("/api/v1/categories", token);
        assertThat(byName(after, "Hotels & stays").get("archived")).isEqualTo(true);
        assertThat(api.post("/api/v1/categories", Map.of("name", "Travel", "kind", "EXPENSE"), token)
                .status().value()).isEqualTo(201);
    }

    @Test
    void mergeMovesTransactionsAndRulesThenArchivesTheSource() {
        List<Map<String, Object>> categories = api.getList("/api/v1/categories", token);
        String cafes = (String) byName(categories, "Cafes & snacks").get("id");
        String restaurants = (String) byName(categories, "Restaurants").get("id");

        Response txn = api.post("/api/v1/transactions", transaction("180", "Chai Point", cafes), token);
        api.post("/api/v1/category-rules", Map.of("categoryId", cafes, "pattern", "starbucks"), token);

        Response merged = api.post("/api/v1/categories/" + cafes + "/merge", Map.of("targetId", restaurants), token);
        assertThat(merged.status().value()).isEqualTo(200);

        Response moved = api.get("/api/v1/transactions/" + txn.string("id"), token);
        assertThat(moved.map("category")).containsEntry("id", restaurants);
        assertThat(api.getList("/api/v1/category-rules", token)).singleElement()
                .satisfies(rule -> assertThat(rule.get("categoryId")).isEqualTo(restaurants));
        assertThat(byName(api.getList("/api/v1/categories", token), "Cafes & snacks").get("archived"))
                .isEqualTo(true);
    }

    @Test
    void mergeRefusesDifferentKindsAndParentsWithSubcategories() {
        List<Map<String, Object>> categories = api.getList("/api/v1/categories", token);
        String groceries = (String) byName(categories, "Groceries").get("id");
        String salary = (String) byName(categories, "Salary").get("id");
        String food = (String) byName(categories, "Food & dining").get("id");

        assertThat(api.post("/api/v1/categories/" + groceries + "/merge", Map.of("targetId", salary), token)
                .string("code")).isEqualTo("KIND_MISMATCH");
        assertThat(api.post("/api/v1/categories/" + food + "/merge", Map.of("targetId", groceries), token)
                .string("code")).isEqualTo("HAS_SUBCATEGORIES");
    }

    static Map<String, Object> transaction(String amount, String merchant, String categoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", amount);
        body.put("direction", "DEBIT");
        body.put("currency", "INR");
        body.put("occurredOn", java.time.LocalDate.now().toString());
        body.put("merchant", merchant);
        body.put("paymentMethod", "UPI");
        if (categoryId != null) {
            body.put("categoryId", categoryId);
        }
        return body;
    }
}
