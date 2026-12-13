package com.expensetracker.core.budgets;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface BudgetRepository extends JpaRepository<Budget, UUID> {

    Optional<Budget> findByIdAndUserId(UUID id, UUID userId);

    List<Budget> findByUserIdOrderByCreatedAtAsc(UUID userId);

    Optional<Budget> findByUserIdAndCategoryId(UUID userId, UUID categoryId);

    Optional<Budget> findByUserIdAndCategoryIdIsNull(UUID userId);
}
