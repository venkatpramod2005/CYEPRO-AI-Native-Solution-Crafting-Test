package com.notification.engine.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Dynamic human-configurable rule for the decision engine.
 * Rules are stored in the database and can be updated at runtime
 * without redeploying the service.
 *
 * Examples:
 *  - Suppress promotions at night (22:00–08:00)
 *  - Force event_type=CRITICAL to NOW
 *  - Channel preference overrides
 *  - Priority boosts for specific sources
 */
@Entity
@Table(name = "rules")
public class Rule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique rule name for identification */
    @Column(name = "rule_name", nullable = false, unique = true)
    private String ruleName;

    /** Rule type: SUPPRESS, FORCE_NOW, CHANNEL_PREF, PRIORITY_BOOST, TIME_WINDOW */
    @Column(name = "rule_type", nullable = false)
    private String ruleType;

    /** Condition expression (JSON): e.g. {"event_type": "promotion", "hour_range": [22, 8]} */
    @Column(name = "condition_json", nullable = false, length = 4000)
    private String conditionJson;

    /** Action value (JSON): e.g. {"decision": "NEVER"} or {"priority_boost": 0.3} */
    @Column(name = "action_json", nullable = false, length = 2000)
    private String actionJson;

    /** Whether the rule is currently active */
    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    /** Rule priority (lower = higher priority, evaluated first) */
    @Column(name = "priority", nullable = false)
    private int priority = 100;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public Rule() {
        this.createdAt = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }

    public String getConditionJson() { return conditionJson; }
    public void setConditionJson(String conditionJson) { this.conditionJson = conditionJson; }

    public String getActionJson() { return actionJson; }
    public void setActionJson(String actionJson) { this.actionJson = actionJson; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
