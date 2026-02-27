package com.notification.engine.repository;

import com.notification.engine.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Event entities.
 * Provides queries for duplicate detection and recent event lookup.
 */
@Repository
public interface EventRepository extends JpaRepository<Event, String> {

    /** Find event by dedupe_key for exact duplicate detection */
    Optional<Event> findByDedupeKey(String dedupeKey);

    /** Find event by content hash for hash-based duplicate detection */
    Optional<Event> findByContentHash(String contentHash);

    /** Find recent events for a user (for near-duplicate comparison) */
    List<Event> findTop10ByUserIdOrderByTimestampDesc(String userId);

    /** Count events by decision type */
    @Query("SELECT COUNT(e) FROM Event e WHERE e.decision = ?1")
    long countByDecision(com.notification.engine.model.Decision decision);

    /** Count all processed events */
    @Query("SELECT COUNT(e) FROM Event e WHERE e.decision IS NOT NULL")
    long countProcessed();
}
