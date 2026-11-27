package com.taiade.ruleengine.domain;

import com.taiade.ruleengine.domain.condition.ComparisonCondition;
import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.condition.Operator;
import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.DecisionResult;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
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

    private static final int PROPERTY_VALUE = 400_000;
    private final RuleEngine engine = DefaultLendingRules.engine();

    /** A mortgage application with the given risk factors; the requested amount is derived from {@code ltv}. */
    private static CaseData.Builder applicant(int credit, double dti, boolean late, double ltv, Double model) {
        return CaseData.builder()
                .applicantId("a").age(35).income(110_000).creditScore(credit).debtToIncome(dti)
                .hasLatePayments(late).propertyValue(PROPERTY_VALUE).requestedAmount((int) Math.round(ltv * PROPERTY_VALUE))
                .loanTermMonths(360).loanPurpose(LoanPurpose.HOME_PURCHASE).loanType(LoanType.CONVENTIONAL)
                .employmentStatus(EmploymentStatus.EMPLOYED).modelApprovalProbability(model);
    }

    @Test
    void strongApplicantIsApprovedWithNoAdverseReasons() {
        DecisionResult r = engine.evaluate(applicant(750, 0.25, false, 0.80, 0.97).build());
        assertEquals(Decision.APPROVE, r.decision());
        assertEquals(130, r.score());
        assertTrue(r.reasons().isEmpty());
        assertEquals(List.of("SCORE_CREDIT_EXCELLENT", "SCORE_DTI_LOW", "SCORE_NO_LATE_PAYMENTS",
                "SCORE_LTV_80_OR_LESS", "SCORE_MODEL_STRONG"), r.matchedRuleIds());
    }

    @Test
    void knockOutRuleRejectsAndStops() {
        DecisionResult r = engine.evaluate(applicant(600, 0.55, true, 0.90, 0.40).build());
        assertEquals(Decision.REJECT, r.decision());
        assertEquals(List.of("KO_DTI_ABOVE_50"), r.matchedRuleIds());
        assertEquals(List.of("Debt-to-income ratio above 50%"), r.reasons());
        assertEquals(2, r.trace().size(), "evaluation stops after the knock-out rule");
    }

    @Test
    void middleApplicantGoesToReview() {
        DecisionResult r = engine.evaluate(applicant(690, 0.40, false, 0.90, 0.70).build());
        assertEquals(70, r.score());
        assertEquals(Decision.REVIEW, r.decision());
    }

    @Test
    void weakApplicantIsRejectedWithSpecificReasons() {
        DecisionResult r = engine.evaluate(applicant(600, 0.45, true, 0.97, 0.30).build());
        assertEquals(Decision.REJECT, r.decision());
        assertEquals(0, r.score());
        assertEquals(List.of(
                "Credit score in fair range (580-669)",
                "Debt-to-income ratio above 43%",
                "Recent late payments on credit history",
                "Down payment below 5% of the property value",
                "Risk model found elevated risk for the requested amount relative to income, debt and property value"),
                r.reasons());
    }

    @Test
    void loanToValueLimitDependsOnLoanProgram() {
        CaseData conventional = applicant(760, 0.30, false, 1.02, 0.90).build();
        CaseData va = conventional.toBuilder().loanType(LoanType.VA).build();
        CaseData vaOverLimit = applicant(760, 0.30, false, 1.06, 0.90).loanType(LoanType.VA).build();

        assertEquals(List.of("KO_LTV_ABOVE_LIMIT"), engine.evaluate(conventional).matchedRuleIds());
        assertFalse(engine.evaluate(va).matchedRuleIds().contains("KO_LTV_ABOVE_LIMIT"),
                "VA loans may finance up to 105% of the value");
        assertEquals(Decision.REJECT, engine.evaluate(vaOverLimit).decision());
    }

    @Test
    void unemployedApplicantIsRoutedToHumanReviewNotAutoRejected() {
        DecisionResult r = engine.evaluate(applicant(760, 0.20, false, 0.70, 0.95)
                .employmentStatus(EmploymentStatus.UNEMPLOYED).build());
        assertEquals(Decision.REVIEW, r.decision());
        assertTrue(r.matchedRuleIds().contains("REVIEW_UNEMPLOYED"));
    }

    @Test
    void missingModelScoreRoutesEvenAStrongApplicantToReview() {
        DecisionResult r = engine.evaluate(applicant(750, 0.25, false, 0.80, null).build());
        assertEquals(Decision.REVIEW, r.decision());
        assertTrue(r.matchedRuleIds().contains("REVIEW_MODEL_UNAVAILABLE"));
        assertTrue(r.reasons().get(0).startsWith("Automated risk model unavailable"));
    }

    @Test
    void traceRecordsEveryEvaluatedRule() {
        DecisionResult r = engine.evaluate(applicant(750, 0.25, false, 0.80, 0.97).build());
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
        DecisionResult r = custom.evaluate(applicant(700, 0.3, false, 0.8, 0.9).build());
        assertEquals(List.of("FIRST"), r.matchedRuleIds());
        assertEquals(Decision.REJECT, r.decision());
    }

    @Test
    void policyDecidesWhenNoRuleSetsDecision() {
        RuleEngine empty = new RuleEngine("t", List.of(), new DecisionPolicy(10, 5));
        assertEquals(Decision.REJECT, empty.evaluate(applicant(700, 0.3, false, 0.8, 0.9).build()).decision());
        assertThrows(IllegalArgumentException.class, () -> new DecisionPolicy(5, 10));
    }
}
