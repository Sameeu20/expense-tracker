package com.expensetracker.core.categories;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.categories.CategoryRule.MatchField;
import com.expensetracker.core.categories.CategoryRule.Operator;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoryRuleTest {

    private static CategoryRule rule(MatchField field, Operator operator, String pattern) {
        return new CategoryRule(UUID.randomUUID(), UUID.randomUUID(), field, operator, pattern, 100, Instant.now());
    }

    @Test
    void containsIgnoresCaseAndSpaces() {
        CategoryRule swiggy = rule(MatchField.MERCHANT, Operator.CONTAINS, " Swiggy ");
        assertThat(swiggy.matches("UPI/DR/412345/SWIGGY/YESB", null)).isTrue();
        assertThat(swiggy.matches("Zomato", null)).isFalse();
        assertThat(swiggy.matches(null, "swiggy")).as("matches only its own field").isFalse();
    }

    @Test
    void equalsAndStartsWith() {
        assertThat(rule(MatchField.MERCHANT, Operator.EQUALS, "uber").matches("Uber", null)).isTrue();
        assertThat(rule(MatchField.MERCHANT, Operator.EQUALS, "uber").matches("Uber Eats", null)).isFalse();
        assertThat(rule(MatchField.NOTE, Operator.STARTS_WITH, "rent").matches(null, "Rent for December")).isTrue();
        assertThat(rule(MatchField.NOTE, Operator.STARTS_WITH, "rent").matches(null, "")).isFalse();
    }
}
