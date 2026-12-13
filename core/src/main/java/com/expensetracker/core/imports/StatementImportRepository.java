package com.expensetracker.core.imports;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface StatementImportRepository extends JpaRepository<StatementImport, UUID> {

    Optional<StatementImport> findByIdAndUserId(UUID id, UUID userId);

    List<StatementImport> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable page);

    Optional<StatementImport> findFirstByUserIdAndFileSha256AndStatusOrderByCreatedAtDesc(UUID userId, String sha256,
            StatementImport.Status status);

    /** Reviews nobody finished: drop them, rows included, after a while. */
    @Modifying
    @Query("delete from StatementImport i where i.status = 'PENDING' and i.createdAt < :before")
    int deletePendingBefore(Instant before);
}
