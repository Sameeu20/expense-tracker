package com.expensetracker.core.categories;

import com.expensetracker.core.categories.CategoryDtos.CategoryResponse;
import com.expensetracker.core.categories.CategoryDtos.CreateCategoryRequest;
import com.expensetracker.core.categories.CategoryDtos.CreateRuleRequest;
import com.expensetracker.core.categories.CategoryDtos.MergeRequest;
import com.expensetracker.core.categories.CategoryDtos.RuleResponse;
import com.expensetracker.core.categories.CategoryDtos.UpdateCategoryRequest;
import com.expensetracker.core.shared.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CategoryController {

    private final CategoryService service;

    CategoryController(CategoryService service) {
        this.service = service;
    }

    /** Flat list ordered for display; build the tree from {@code parentId}. Archived categories included. */
    @GetMapping("/categories")
    List<CategoryResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt)).stream().map(CategoryResponse::of).toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    CategoryResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCategoryRequest request) {
        return CategoryResponse.of(service.create(CurrentUser.id(jwt), request));
    }

    @PutMapping("/categories/{id}")
    CategoryResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody UpdateCategoryRequest request) {
        return CategoryResponse.of(service.update(CurrentUser.id(jwt), id, request));
    }

    @PostMapping("/categories/{id}/merge")
    CategoryResponse merge(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody MergeRequest request) {
        return CategoryResponse.of(service.merge(CurrentUser.id(jwt), id, request.targetId()));
    }

    @GetMapping("/category-rules")
    List<RuleResponse> rules(@AuthenticationPrincipal Jwt jwt) {
        return service.rules(CurrentUser.id(jwt)).stream().map(RuleResponse::of).toList();
    }

    @PostMapping("/category-rules")
    @ResponseStatus(HttpStatus.CREATED)
    RuleResponse createRule(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRuleRequest request) {
        return RuleResponse.of(service.createRule(CurrentUser.id(jwt), request));
    }

    @DeleteMapping("/category-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteRule(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.deleteRule(CurrentUser.id(jwt), id);
    }
}
