package com.taiade.ruleengine.domain.rule;

import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.TraceEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * DecisionContext is the "working memory" while rules are being evaluated/applied.
 * It holds the current decision, score, reasons, matched rule IDs and the evaluation trace.
 */
public class DecisionContext {

    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 200;

    private Decision decision;
    private int score;
    private final List<String> reasons = new ArrayList<>();
    private final List<String> matchedRulesIDs = new ArrayList<>();
    private final List<TraceEntry> trace = new ArrayList<>();

    @Override
    public String toString() {
        return "DecisionContext{" +
                "decision=" + decision +
                ", score=" + score +
                ", reasons=" + reasons +
                ", matchedRulesIDs=" + matchedRulesIDs +
                '}';
    }

    public Decision getDecision() {
        return decision;
    }

    public void setDecision(Decision decision) {
        this.decision = decision;
    }

    public int getScore() {
        return score;
    }

    /** Adds (or subtracts) points. The running score is clamped to [MIN_SCORE, MAX_SCORE]. */
    public void addScore(int delta) {
        this.score = Math.max(MIN_SCORE, Math.min(MAX_SCORE, this.score + delta));
    }

    public List<String> getReasons() {
        return reasons;
    }

    public void addReason(String reason) {
        reasons.add(reason);
    }

    public List<String> getMatchedRulesIDs() {
        return matchedRulesIDs;
    }

    public void addMatchedRulesID(String ruleID) {
        matchedRulesIDs.add(ruleID);
    }

    public List<TraceEntry> getTrace() {
        return trace;
    }

    public void addTrace(TraceEntry entry) {
        trace.add(entry);
    }
}
