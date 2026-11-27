package com.taiade.ruleengine.domain.rule;

/**
 * RuleAction is the thing a rule does when it matches.
 * Ex: add points to the score, add a reason, or set the decision to REJECT.
 */
public interface RuleAction {
    void apply(DecisionContext context);

    /** Short human-readable description, shown by GET /api/v1/rules. */
    default String describe() {
        return getClass().getSimpleName();
    }
}
