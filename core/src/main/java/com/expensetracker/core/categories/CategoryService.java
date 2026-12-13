package com.expensetracker.core.categories;

import com.expensetracker.core.categories.CategoryDtos.CreateCategoryRequest;
import com.expensetracker.core.categories.CategoryDtos.CreateRuleRequest;
import com.expensetracker.core.categories.CategoryDtos.UpdateCategoryRequest;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CategoryService {

    private final CategoryRepository categories;
    private final CategoryRuleRepository rules;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    CategoryService(CategoryRepository categories, CategoryRuleRepository rules, ApplicationEventPublisher events,
            Clock clock) {
        this.categories = categories;
        this.rules = rules;
        this.events = events;
        this.clock = clock;
    }

    /** Creates the default tree once per user. Safe to call repeatedly. */
    @Transactional
    void ensureDefaults(UUID userId) {
        if (categories.existsByUserId(userId)) {
            return;
        }
        Instant now = clock.instant();
        int order = 0;
        for (DefaultCategories.Node top : DefaultCategories.TREE) {
            Category parent = categories.save(new Category(userId, null, top.name(), top.kind(), top.icon(),
                    top.colour(), top.key(), order++, now));
            int childOrder = 0;
            for (DefaultCategories.Node child : top.children()) {
                categories.save(new Category(userId, parent.getId(), child.name(), top.kind(), child.icon(),
                        top.colour(), child.key(), childOrder++, now));
            }
        }
    }

    @Transactional
    List<Category> list(UUID userId) {
        ensureDefaults(userId);
        return categories.findByUserIdOrderBySortOrderAscNameAsc(userId);
    }

    @Transactional
    Category create(UUID userId, CreateCategoryRequest request) {
        ensureDefaults(userId);
        CategoryKind kind = request.kind();
        String colour = request.colour();
        if (request.parentId() != null) {
            Category parent = require(userId, request.parentId());
            if (parent.getParentId() != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "TOO_DEEP",
                        "Categories can only be nested one level deep.");
            }
            if (parent.isArchived()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PARENT_ARCHIVED", "The parent category is archived.");
            }
            kind = parent.getKind();
            colour = colour == null ? parent.getColour() : colour;
        } else if (kind == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KIND_REQUIRED",
                    "Choose whether a top-level category is for expenses, income or transfers.");
        }
        Category category = new Category(userId, request.parentId(), request.name().trim(), kind, request.icon(),
                colour, null, 1000, clock.instant());
        return saveUnique(category);
    }

    @Transactional
    Category update(UUID userId, UUID id, UpdateCategoryRequest request) {
        Category category = require(userId, id);
        Instant now = clock.instant();
        category.update(request.name().trim(), request.icon(), request.colour(), now);
        if (request.archived() != category.isArchived()) {
            category.setArchived(request.archived(), now);
            if (category.getParentId() == null) {
                // Archiving a parent archives its children; restoring it leaves children as they are.
                if (request.archived()) {
                    categories.findByUserIdAndParentId(userId, id).forEach(child -> child.setArchived(true, now));
                }
            } else if (!request.archived() && require(userId, category.getParentId()).isArchived()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PARENT_ARCHIVED",
                        "Restore the parent category first.");
            }
        }
        return saveUnique(category);
    }

    /**
     * Moves everything filed under {@code sourceId} (transactions and rules) to {@code targetId} and archives
     * the source. A category with active subcategories cannot be merged.
     */
    @Transactional
    Category merge(UUID userId, UUID sourceId, UUID targetId) {
        if (Objects.equals(sourceId, targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SAME_CATEGORY", "Pick a different category to merge into.");
        }
        Category source = require(userId, sourceId);
        Category target = require(userId, targetId);
        if (target.isArchived()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TARGET_ARCHIVED", "You cannot merge into an archived category.");
        }
        if (source.getKind() != target.getKind()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KIND_MISMATCH",
                    "Both categories must be of the same kind (expense, income or transfer).");
        }
        if (Objects.equals(target.getParentId(), sourceId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MERGE_INTO_CHILD",
                    "You cannot merge a category into one of its own subcategories.");
        }
        boolean hasActiveChildren = categories.findByUserIdAndParentId(userId, sourceId).stream()
                .anyMatch(child -> !child.isArchived());
        if (hasActiveChildren) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HAS_SUBCATEGORIES",
                    "Merge or archive this category's subcategories first.");
        }
        Instant now = clock.instant();
        rules.findByUserIdAndCategoryId(userId, sourceId).forEach(rule -> rule.moveTo(targetId));
        events.publishEvent(new CategoriesMerged(userId, sourceId, targetId));
        source.setArchived(true, now);
        return target;
    }

    @Transactional(readOnly = true)
    List<CategoryRule> rules(UUID userId) {
        return rules.findByUserIdOrderByPriorityAscCreatedAtAsc(userId);
    }

    @Transactional
    CategoryRule createRule(UUID userId, CreateRuleRequest request) {
        Category category = require(userId, request.categoryId());
        if (category.isArchived()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_ARCHIVED", "That category is archived.");
        }
        return rules.save(new CategoryRule(userId, category.getId(),
                request.matchField() == null ? CategoryRule.MatchField.MERCHANT : request.matchField(),
                request.operator() == null ? CategoryRule.Operator.CONTAINS : request.operator(),
                request.pattern().trim(),
                request.priority() == null ? 100 : request.priority(),
                clock.instant()));
    }

    @Transactional
    void deleteRule(UUID userId, UUID ruleId) {
        rules.delete(rules.findByIdAndUserId(ruleId, userId).orElseThrow(() -> new NotFoundException("Rule")));
    }

    Category require(UUID userId, UUID id) {
        return categories.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Category"));
    }

    private Category saveUnique(Category category) {
        try {
            return categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "NAME_TAKEN",
                    "A category with this name already exists here.");
        }
    }
}
