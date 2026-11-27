package com.taiade.ruleengine.domain.rule;

import com.taiade.ruleengine.domain.decision.Decision;

/**
 * Turns a final score into a decision when no rule set the decision explicitly
 * (hard "knock-out" rules set it directly; scoring rules only move the score).
 */
public record DecisionPolicy(int approveAtOrAbove, int reviewAtOrAbove) {

    public static final DecisionPolicy DEFAULT = new DecisionPolicy(100, 70);

    public DecisionPolicy {
        if (reviewAtOrAbove > approveAtOrAbove) {
            throw new IllegalArgumentException("reviewAtOrAbove must be <= approveAtOrAbove");
        }
    }

    public Decision decide(int score) {
        if (score >= approveAtOrAbove) {
            return Decision.APPROVE;
        }
        if (score >= reviewAtOrAbove) {
            return Decision.REVIEW;
        }
        return Decision.REJECT;
    }
}
