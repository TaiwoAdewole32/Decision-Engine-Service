package com.taiade.ruleengine.domain;

import com.taiade.ruleengine.domain.condition.ComparisonCondition;
import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.condition.Operator;
import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.DecisionResult;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.rule.DecisionPolicy;
import com.taiade.ruleengine.domain.rule.DefaultLendingRules;
import com.taiade.ruleengine.domain.rule.Rule;
import com.taiade.ruleengine.domain.rule.RuleEngine;
import com.taiade.ruleengine.domain.rule.action.AddReasonAction;
import com.taiade.ruleengine.domain.rule.action.AddScoreAction;
import com.taiade.ruleengine.domain.rule.action.SetDecisionAction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleEngineTest {

    private final RuleEngine engine = DefaultLendingRules.engine();

    private static CaseData applicant(int credit, double dti, boolean late, int income, int amount, EmploymentStatus emp) {
        return new CaseData("a", 35, income, credit, dti, late, amount, LoanPurpose.PERSONAL, emp);
    }

    @Test
    void strongApplicantIsApprovedWithNoAdverseReasons() {
        DecisionResult r = engine.evaluate(applicant(750, 0.25, false, 81000, 20000, EmploymentStatus.EMPLOYED));
        assertEquals(Decision.APPROVE, r.decision());
        assertEquals(120, r.score());
        assertTrue(r.reasons().isEmpty());
        assertEquals(List.of("SCORE_CREDIT_EXCELLENT", "SCORE_DTI_LOW", "SCORE_NO_LATE_PAYMENTS", "SCORE_LTI_MODEST"),
                r.matchedRuleIds());
    }

    @Test
    void knockOutRuleRejectsAndStops() {
        DecisionResult r = engine.evaluate(applicant(600, 0.55, true, 28000, 40000, EmploymentStatus.EMPLOYED));
        assertEquals(Decision.REJECT, r.decision());
        assertEquals(List.of("KO_DTI_ABOVE_50"), r.matchedRuleIds());
        assertEquals(List.of("Debt-to-income ratio above 50%"), r.reasons());
        assertEquals(2, r.trace().size(), "evaluation stops after the knock-out rule");
    }

    @Test
    void middleApplicantGoesToReview() {
        DecisionResult r = engine.evaluate(applicant(690, 0.40, false, 60000, 18000, EmploymentStatus.EMPLOYED));
        assertEquals(90, r.score());
        assertEquals(Decision.REVIEW, r.decision());
    }

    @Test
    void lowScoreIsRejectedWithSpecificReasons() {
        DecisionResult r = engine.evaluate(applicant(600, 0.45, true, 30000, 25000, EmploymentStatus.EMPLOYED));
        assertEquals(Decision.REJECT, r.decision());
        assertTrue(r.reasons().contains("Recent late payments on credit history"));
        assertTrue(r.reasons().contains("Requested amount is high relative to income"));
        assertTrue(r.reasons().contains("Debt-to-income ratio above 43%"));
    }

    @Test
    void unemployedApplicantIsRoutedToHumanReviewNotAutoRejected() {
        DecisionResult r = engine.evaluate(applicant(760, 0.20, false, 20000, 3000, EmploymentStatus.UNEMPLOYED));
        assertEquals(Decision.REVIEW, r.decision());
        assertTrue(r.matchedRuleIds().contains("REVIEW_UNEMPLOYED"));
    }

    @Test
    void traceRecordsEveryEvaluatedRule() {
        DecisionResult r = engine.evaluate(applicant(750, 0.25, false, 81000, 20000, EmploymentStatus.EMPLOYED));
        assertEquals(engine.getRules().size(), r.trace().size());
        assertTrue(r.trace().stream().anyMatch(t -> !t.matched()));
        assertTrue(r.trace().get(0).details().contains("actual value: 750"));
    }

    @Test
    void acceptsImmutableRuleListsAndSortsByPriority() {
        Rule second = new Rule("SECOND", new ComparisonCondition(Field.AGE, Operator.GREATER_THAN, 0),
                List.of(new AddScoreAction(1)), 2, false);
        Rule first = new Rule("FIRST", new ComparisonCondition(Field.AGE, Operator.GREATER_THAN, 0),
                List.of(new AddReasonAction("first"), new SetDecisionAction(Decision.REJECT)), 1, true);
        RuleEngine custom = new RuleEngine(List.of(second, first)); // List.of is immutable: used to throw
        DecisionResult r = custom.evaluate(applicant(700, 0.3, false, 50000, 1000, EmploymentStatus.EMPLOYED));
        assertEquals(List.of("FIRST"), r.matchedRuleIds());
        assertEquals(Decision.REJECT, r.decision());
    }

    @Test
    void policyDecidesWhenNoRuleSetsDecision() {
        RuleEngine empty = new RuleEngine("t", List.of(), new DecisionPolicy(10, 5));
        assertEquals(Decision.REJECT, empty.evaluate(applicant(700, 0.3, false, 1, 1, EmploymentStatus.EMPLOYED)).decision());
        assertThrows(IllegalArgumentException.class, () -> new DecisionPolicy(5, 10));
    }
}
