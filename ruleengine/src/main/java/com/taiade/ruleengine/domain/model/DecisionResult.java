package com.taiade.ruleengine.domain.model;

import com.taiade.ruleengine.domain.decision.Decision;

import java.util.List;

/**
 * Output of the rule engine: the final decision, the score that produced it, the reasons
 * (used as adverse-action reasons when a loan is rejected), the rules that fired, and a full
 * evaluation trace.
 */
public record DecisionResult(
        Decision decision,
        int score,
        List<String> reasons,
        List<String> matchedRuleIds,
        List<TraceEntry> trace
) {
    public DecisionResult {
        reasons = List.copyOf(reasons);
        matchedRuleIds = List.copyOf(matchedRuleIds);
        trace = List.copyOf(trace);
    }
}
