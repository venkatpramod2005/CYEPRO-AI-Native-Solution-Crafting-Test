package com.notification.engine.controller;

import com.notification.engine.dto.RuleRequest;
import com.notification.engine.model.Rule;
import com.notification.engine.repository.RuleRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST controller for managing human-configurable decision rules.
 *
 * Endpoints:
 *   POST /rules/update  → create or update a rule
 *   GET  /rules         → list all rules
 *
 * Rules are stored dynamically and evaluated at runtime
 * without requiring a service redeploy.
 */
@RestController
public class RulesController {

    private static final Logger log = LoggerFactory.getLogger(RulesController.class);
    private final RuleRepository ruleRepository;

    public RulesController(RuleRepository ruleRepository) {
        this.ruleRepository = ruleRepository;
    }

    /**
     * Create or update a decision rule.
     * If a rule with the same name exists, it is updated; otherwise a new one is created.
     */
    @PostMapping("/rules/update")
    public ResponseEntity<?> createOrUpdateRule(@Valid @RequestBody RuleRequest request) {
        log.info("Creating/updating rule: {}", request.getRuleName());

        Optional<Rule> existingOpt = ruleRepository.findByRuleName(request.getRuleName());
        Rule rule;

        if (existingOpt.isPresent()) {
            rule = existingOpt.get();
            rule.setRuleType(request.getRuleType());
            rule.setConditionJson(request.getConditionJson());
            rule.setActionJson(request.getActionJson());
            rule.setEnabled(request.isEnabled());
            rule.setPriority(request.getPriority());
            rule.setUpdatedAt(Instant.now());
        } else {
            rule = new Rule();
            rule.setRuleName(request.getRuleName());
            rule.setRuleType(request.getRuleType());
            rule.setConditionJson(request.getConditionJson());
            rule.setActionJson(request.getActionJson());
            rule.setEnabled(request.isEnabled());
            rule.setPriority(request.getPriority());
        }

        ruleRepository.save(rule);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "rule_name", rule.getRuleName(),
                "message", existingOpt.isPresent() ? "Rule updated" : "Rule created"
        ));
    }

    /**
     * List all configured rules.
     */
    @GetMapping("/rules")
    public ResponseEntity<List<Rule>> listRules() {
        return ResponseEntity.ok(ruleRepository.findAll());
    }
}
