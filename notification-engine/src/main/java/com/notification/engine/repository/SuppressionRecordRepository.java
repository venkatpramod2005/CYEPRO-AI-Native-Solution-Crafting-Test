package com.notification.engine.repository;

import com.notification.engine.model.SuppressionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for SuppressionRecord entities.
 * Tracks all suppressed notifications for audit and metrics.
 */
@Repository
public interface SuppressionRecordRepository extends JpaRepository<SuppressionRecord, Long> {

    /** Count suppression records by reason */
    long countByReason(String reason);
}
