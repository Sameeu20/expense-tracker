package com.expensetracker.core.categories;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

final class CategoryDtos {

    private CategoryDtos() {
    }

    record CategoryResponse(
            UUID id, UUID parentId, String name, CategoryKind kind, String icon, String colour, boolean archived) {

        static CategoryResponse of(Category c) {
            return new CategoryResponse(c.getId(), c.getParentId(), c.getName(), c.getKind(), c.getIcon(),
                    c.getColour(), c.isArchived());
        }
    }

    /** {@code kind} is required for a top-level category; a subcategory always takes its parent's kind. */
    record CreateCategoryRequest(
            @NotBlank @Size(max = 60) String name,
            UUID parentId,
            CategoryKind kind,
            @Size(max = 32) String icon,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #22c55e") String colour) {
    }

    record UpdateCategoryRequest(
            @NotBlank @Size(max = 60) String name,
            @Size(max = 32) String icon,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #22c55e") String colour,
            boolean archived) {
    }

    record MergeRequest(@NotNull UUID targetId) {
    }

    record RuleResponse(
            UUID id, UUID categoryId, CategoryRule.MatchField matchField, CategoryRule.Operator operator,
            String pattern, int priority, Instant createdAt) {

        static RuleResponse of(CategoryRule r) {
            return new RuleResponse(r.getId(), r.getCategoryId(), r.getMatchField(), r.getOperator(), r.getPattern(),
                    r.getPriority(), r.getCreatedAt());
        }
    }

    record CreateRuleRequest(
            @NotNull UUID categoryId,
            CategoryRule.MatchField matchField,
            CategoryRule.Operator operator,
            @NotBlank @Size(max = 120) String pattern,
            @Min(0) @Max(10000) Integer priority) {
    }
}
