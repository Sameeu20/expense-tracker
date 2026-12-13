package com.expensetracker.core.transactions;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserId(UUID id, UUID userId);

    @Query("select t from Transaction t where t.userId = :userId and t.deletedAt is null "
            + "and (:onlyUncategorized = false or t.categoryId is null)")
    List<Transaction> findForRules(UUID userId, boolean onlyUncategorized);

    @Modifying
    @Query("update Transaction t set t.categoryId = :targetId, t.updatedAt = :now "
            + "where t.userId = :userId and t.categoryId = :sourceId")
    int moveCategory(UUID userId, UUID sourceId, UUID targetId, Instant now);
}
