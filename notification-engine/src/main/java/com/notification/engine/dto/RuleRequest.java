package com.notification.engine.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for creating or updating a decision rule.
 */
public class RuleRequest {

    @NotBlank(message = "rule_name is required")
    private String ruleName;

    @NotBlank(message = "rule_type is required")
    private String ruleType;

    @NotBlank(message = "condition_json is required")
    private String conditionJson;

    @NotBlank(message = "action_json is required")
    private String actionJson;

    private boolean enabled = true;

    private int priority = 100;

    // --- Getters and Setters ---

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
}
