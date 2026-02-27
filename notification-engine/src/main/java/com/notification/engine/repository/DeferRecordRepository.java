package com.notification.engine.repository;

import com.notification.engine.model.DeferRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * Repository for DeferRecord entities.
 * Supports the scheduler in finding records ready for re-evaluation.
 */
@Repository
public interface DeferRecordRepository extends JpaRepository<DeferRecord, Long> {

    /** Find unprocessed deferred records that are due for re-evaluation */
    List<DeferRecord> findByProcessedFalseAndScheduledTimeBefore(Instant now);

    /** Count total deferred records */
    long countByProcessedFalse();
}
