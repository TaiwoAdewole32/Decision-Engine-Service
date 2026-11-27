package com.taiade.ruleengine.domain.rule;

import com.taiade.ruleengine.domain.condition.Condition;
import com.taiade.ruleengine.domain.model.CaseData;

import java.util.List;

/**
 * Rule represents a business rule in the rule engine.
 * Each rule has an ID, a human-readable description, a condition, actions to run on match,
 * a priority (lower runs first) and a flag to stop evaluation after it matches.
 */
public class Rule {

    private final String id;
    private final String description;
    private final Condition condition;
    private final List<RuleAction> actions;
    private final int priority;
    private final boolean stopOnMatch;

    public Rule(String id, Condition condition, List<RuleAction> actions, int priority, boolean stopOnMatch) {
        this(id, id, condition, actions, priority, stopOnMatch);
    }

    public Rule(String id, String description, Condition condition, List<RuleAction> actions,
                int priority, boolean stopOnMatch) {
        this.id = id;
        this.description = description;
        this.condition = condition;
        this.actions = List.copyOf(actions);
        this.priority = priority;
        this.stopOnMatch = stopOnMatch;
    }

    public String getId() { return id; }
    public String getDescription() { return description; }
    public Condition getCondition() { return condition; }
    public List<RuleAction> getActions() { return actions; }
    public int getPriority() { return priority; }
    public boolean isStopOnMatch() { return stopOnMatch; }

    public boolean matches(CaseData data) {
        return condition.evaluate(data);
    }

    public void applyActions(DecisionContext context) {
        for (RuleAction action : actions) {
            action.apply(context);
        }
    }

    public String explain(CaseData data) {
        StringBuilder sb = new StringBuilder();
        sb.append("Rule ID: ").append(id).append("\n");
        sb.append("Priority: ").append(priority).append("\n");
        sb.append("Condition Explanation:\n").append(condition.explain(data)).append("\n");
        sb.append("Actions:\n");
        for (RuleAction action : actions) {
            sb.append(" - ").append(action.describe()).append("\n");
        }
        return sb.toString();
    }
}
