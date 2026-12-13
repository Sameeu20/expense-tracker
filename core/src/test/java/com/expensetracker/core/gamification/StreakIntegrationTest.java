package com.expensetracker.core.gamification;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import com.expensetracker.core.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** Runs on a pinned clock in March 2027 (31 days); noon in India is 06:30 UTC. */
class StreakIntegrationTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    @Autowired
    MutableClock clock;

    @Autowired
    StreakJob job;

    ApiClient api;
    String token;

    @BeforeEach
    void setUp() {
        clock.set(Instant.parse("2027-03-10T06:30:00Z"));
        api = new ApiClient(port);
        token = api.newUser();
    }

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    @Test
    void noStreakUntilThereIsAnOverallBudget() {
        Map<String, Object> streak = progress().map("streak");
        assertThat(streak).containsEntry("active", false).containsEntry("current", 0);
        assertThat(streak.get("today")).isNull();
    }

    @Test
    void daysCloseAtMidnightAndCorrectionsInTheGraceWindowCount() {
        // 22 days left in March including the 10th: 2200 / 22 = 100 a day.
        api.post("/api/v1/budgets", Map.of("amount", "2200"), token);
        Map<String, Object> today = (Map<String, Object>) progress().map("streak").get("today");
        assertThat(today).containsEntry("allowance", "100.00").containsEntry("onTrack", true);

        spend("50", "2027-03-10");
        nextDay();
        job.closeFinishedDays();
        Response progress = progress();
        assertThat(progress.map("streak")).containsEntry("current", 1).containsEntry("best", 1);
        assertThat(progress.map("xp")).as("30 for the first budget, 10 for the day").containsEntry("total", 40);
        assertThat(days(progress).getFirst()).containsEntry("day", "2027-03-10").containsEntry("result", "UNDER");

        // 11 March: (2200 − 50) / 21 = 102.38
        assertThat((Map<String, Object>) progress.map("streak").get("today")).containsEntry("allowance", "102.38");
        Response big = spend("500", "2027-03-11");
        nextDay();
        progress = progress();
        assertThat(progress.map("streak")).containsEntry("current", 0).containsEntry("best", 1);
        assertThat(days(progress).get(1)).containsEntry("result", "OVER");

        // Deleting yesterday's mistake inside the grace window rescues the day.
        api.delete("/api/v1/transactions/" + big.string("id"), token);
        progress = progress();
        assertThat(progress.map("streak")).containsEntry("current", 2);
        assertThat(progress.map("xp")).containsEntry("total", 50);

        // Outside the grace window, late entries no longer change closed days.
        clock.advance(Duration.ofDays(5));
        progress();
        spend("5000", "2027-03-10");
        assertThat(days(progress()).getFirst()).containsEntry("result", "UNDER");
    }

    @Test
    void raisingTheBudgetMidDayDoesNotChangeTodaysAllowance() {
        Response budget = api.post("/api/v1/budgets", Map.of("amount", "2200"), token);
        progress();
        api.put("/api/v1/budgets/" + budget.string("id"), Map.of("amount", "22000"), token);
        assertThat((Map<String, Object>) progress().map("streak").get("today")).containsEntry("allowance", "100.00");
    }

    @Test
    void aWeekEarnsAMilestoneAndAFreezeThatSavesTheNextOverDay() {
        api.post("/api/v1/budgets", Map.of("amount", "2200"), token);
        progress();
        for (int i = 0; i < 7; i++) {
            nextDay();
            job.closeFinishedDays();
        }
        Map<String, Object> streak = progress().map("streak");
        assertThat(streak).containsEntry("current", 7).containsEntry("freezes", 1);
        assertThat(titles()).contains("7-day streak!");

        spend("9999", LocalDate.parse("2027-03-17").toString());
        nextDay();
        job.closeFinishedDays();
        streak = progress().map("streak");
        assertThat(streak).containsEntry("current", 7).containsEntry("freezes", 0);
        assertThat(titles()).first().isEqualTo("A streak freeze saved your streak");
    }

    private void nextDay() {
        clock.advance(Duration.ofDays(1));
    }

    private Response progress() {
        Response response = api.get("/api/v1/progress", token);
        assertThat(response.status().value()).as(response.body().toString()).isEqualTo(200);
        return response;
    }

    private List<Map<String, Object>> days(Response progress) {
        return progress.list("days");
    }

    private Response spend(String amount, String date) {
        Response response = api.post("/api/v1/transactions", Map.of("direction", "DEBIT", "amount", amount,
                "currency", "INR", "occurredOn", date, "merchant", "Test", "paymentMethod", "UPI"), token);
        assertThat(response.status().value()).as(response.body().toString()).isEqualTo(201);
        return response;
    }

    private List<String> titles() {
        return api.getList("/api/v1/notifications", token).stream().map(n -> (String) n.get("title")).toList();
    }
}
