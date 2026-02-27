package com.notification.engine.repository;

import com.notification.engine.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for AuditLog entities.
 * Provides queries for audit trail and metrics calculation.
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /** Find all audit entries for a specific event */
    List<AuditLog> findByEventIdOrderByTimestampDesc(String eventId);

    /** Count audit entries where fallback was used */
    long countByFallbackUsedTrue();

    /** Average processing time across all decisions */
    @Query("SELECT AVG(a.processingTimeMs) FROM AuditLog a WHERE a.processingTimeMs IS NOT NULL")
    Double averageProcessingTimeMs();
}
