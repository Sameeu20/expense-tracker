package com.expensetracker.core.categories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CategoryRuleRepository extends JpaRepository<CategoryRule, UUID> {

    List<CategoryRule> findByUserIdOrderByPriorityAscCreatedAtAsc(UUID userId);

    List<CategoryRule> findByUserIdAndCategoryId(UUID userId, UUID categoryId);

    Optional<CategoryRule> findByIdAndUserId(UUID id, UUID userId);
}
