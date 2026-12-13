package com.expensetracker.core.categories;

import com.expensetracker.core.shared.ApiException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The categories module's API for other modules. */
@Service
public class CategoryDirectory {

    private final CategoryRepository categories;
    private final CategoryRuleRepository rules;
    private final CategoryService service;

    CategoryDirectory(CategoryRepository categories, CategoryRuleRepository rules, CategoryService service) {
        this.categories = categories;
        this.rules = rules;
        this.service = service;
    }

    /** A category the user may file a transaction under: theirs and not archived. Otherwise a 400. */
    @Transactional(readOnly = true)
    public CategoryRef requireUsable(UUID userId, UUID categoryId) {
        Category category = categories.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_CATEGORY",
                        "That category does not exist."));
        if (category.isArchived()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_ARCHIVED", "That category is archived.");
        }
        return toRef(category);
    }

    /** All of the user's categories, archived ones included, by id. */
    @Transactional
    public Map<UUID, CategoryRef> all(UUID userId) {
        return service.list(userId).stream()
                .map(CategoryDirectory::toRef)
                .collect(Collectors.toMap(CategoryRef::id, Function.identity()));
    }

    /** The given categories plus all of their subcategories, so filtering by "Food" includes "Food delivery". */
    @Transactional(readOnly = true)
    public Set<UUID> withSubcategories(UUID userId, Collection<UUID> ids) {
        Set<UUID> result = new HashSet<>(ids);
        for (Category category : categories.findByUserIdOrderBySortOrderAscNameAsc(userId)) {
            if (category.getParentId() != null && ids.contains(category.getParentId())) {
                result.add(category.getId());
            }
        }
        return result;
    }

    /** The category picked by the user's first matching rule, by priority then age. */
    @Transactional(readOnly = true)
    public Optional<UUID> suggestFromRules(UUID userId, String merchant, String note) {
        return matcher(userId).match(merchant, note);
    }

    /** Loads the user's rules once, for categorizing many transactions in a row. */
    @Transactional(readOnly = true)
    public RuleMatcher matcher(UUID userId) {
        List<CategoryRule> ordered = rules.findByUserIdOrderByPriorityAscCreatedAtAsc(userId);
        Set<UUID> usable = categories.findByUserIdOrderBySortOrderAscNameAsc(userId).stream()
                .filter(c -> !c.isArchived())
                .map(Category::getId)
                .collect(Collectors.toSet());
        return (merchant, note) -> ordered.stream()
                .filter(rule -> usable.contains(rule.getCategoryId()))
                .filter(rule -> rule.matches(merchant, note))
                .map(CategoryRule::getCategoryId)
                .findFirst();
    }

    @FunctionalInterface
    public interface RuleMatcher {
        Optional<UUID> match(String merchant, String note);
    }

    static CategoryRef toRef(Category c) {
        return new CategoryRef(c.getId(), c.getParentId(), c.getName(), c.getKind(), c.getColour(), c.isArchived());
    }
}
