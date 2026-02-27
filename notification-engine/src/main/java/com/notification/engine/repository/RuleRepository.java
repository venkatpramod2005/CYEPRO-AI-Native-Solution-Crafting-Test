package com.notification.engine.repository;

import com.notification.engine.model.Rule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Rule entities.
 * Provides lookup for active rules and individual rule management.
 */
@Repository
public interface RuleRepository extends JpaRepository<Rule, Long> {

    /** Get all enabled rules, ordered by priority (lower = higher priority) */
    List<Rule> findByEnabledTrueOrderByPriorityAsc();

    /** Find a rule by its unique name */
    Optional<Rule> findByRuleName(String ruleName);
}
