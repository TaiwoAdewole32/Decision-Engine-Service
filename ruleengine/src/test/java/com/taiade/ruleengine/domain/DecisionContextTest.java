package com.taiade.ruleengine.domain;

import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.rule.DecisionContext;
import com.taiade.ruleengine.domain.rule.action.AddReasonAction;
import com.taiade.ruleengine.domain.rule.action.AddScoreAction;
import com.taiade.ruleengine.domain.rule.action.SetDecisionAction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DecisionContextTest {

    private final DecisionContext context = new DecisionContext();

    @Test
    void initialState() {
        assertNull(context.getDecision());
        assertEquals(0, context.getScore());
        assertTrue(context.getReasons().isEmpty());
        assertTrue(context.getMatchedRulesIDs().isEmpty());
        assertTrue(context.getTrace().isEmpty());
    }

    @Test
    void scoreAccumulatesAndIsClampedToRange() {
        context.addScore(10);
        context.addScore(5);
        context.addScore(-3);
        assertEquals(12, context.getScore());

        context.addScore(-20); // would go negative -> clamped
        assertEquals(DecisionContext.MIN_SCORE, context.getScore());

        context.addScore(500); // over the cap -> clamped
        assertEquals(DecisionContext.MAX_SCORE, context.getScore());
    }

    @Test
    void actionsMutateContext() {
        new AddScoreAction(30).apply(context);
        new AddReasonAction("Credit score below threshold").apply(context);
        new SetDecisionAction(Decision.REJECT).apply(context);
        assertEquals("DecisionContext{decision=REJECT, score=30, reasons=[Credit score below threshold], matchedRulesIDs=[]}",
                context.toString());
    }

    @Test
    void actionsDescribeThemselves() {
        assertEquals("Subtract 15 points", new AddScoreAction(-15).describe());
        assertEquals("Set decision to REVIEW", new SetDecisionAction(Decision.REVIEW).describe());
    }
}
