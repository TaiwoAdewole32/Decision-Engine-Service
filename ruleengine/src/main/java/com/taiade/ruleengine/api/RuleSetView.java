package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.rule.RuleAction;
import com.taiade.ruleengine.domain.rule.RuleEngine;
import com.taiade.ruleengine.fairness.RuleSetLinter;

import java.util.List;

/** Read-only, human-friendly view of the active rule set, so reviewers can audit the logic itself. */
public record RuleSetView(
        String version,
        int approveAtOrAbove,
        int reviewAtOrAbove,
        List<String> fairnessWarnings,
        List<RuleView> rules
) {
    public record RuleView(String id, String description, int priority, boolean stopOnMatch,
                           List<String> fieldsRead, List<String> actions) {
    }

    public static RuleSetView of(RuleEngine engine) {
        List<RuleView> rules = engine.getRules().stream()
                .map(r -> new RuleView(
                        r.getId(),
                        r.getDescription(),
                        r.getPriority(),
                        r.isStopOnMatch(),
                        r.getCondition().referencedFields().stream().map(Enum::name).sorted().toList(),
                        r.getActions().stream().map(RuleAction::describe).toList()))
                .toList();
        return new RuleSetView(engine.getVersion(), engine.getPolicy().approveAtOrAbove(),
                engine.getPolicy().reviewAtOrAbove(), RuleSetLinter.lint(engine.getRules()), rules);
    }
}
