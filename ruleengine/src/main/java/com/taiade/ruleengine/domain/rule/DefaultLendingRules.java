package com.taiade.ruleengine.domain.rule;

import com.taiade.ruleengine.domain.condition.AndCondition;
import com.taiade.ruleengine.domain.condition.ComparisonCondition;
import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.condition.Operator;
import com.taiade.ruleengine.domain.condition.OrCondition;
import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanType;
import com.taiade.ruleengine.domain.rule.action.AddReasonAction;
import com.taiade.ruleengine.domain.rule.action.AddScoreAction;
import com.taiade.ruleengine.domain.rule.action.SetDecisionAction;

import java.util.List;

/**
 * The default, versioned mortgage rule set: underwriting rules plus the score from the HMDA-trained
 * ML model.
 *
 * <p>Conventions:
 * <ul>
 *   <li>Knock-out rules (priority &lt; 10) set the decision directly.</li>
 *   <li>Scoring rules (priority &gt;= 10) only move the score; {@link DecisionPolicy} turns the score into a decision.</li>
 *   <li>Reasons are only added for factors that HURT an application, so a rejection always carries
 *       specific adverse-action reasons (as ECOA / Regulation B requires) instead of a vague "denied".</li>
 *   <li>No rule reads age or any protected characteristic. Unemployment routes to human review
 *       rather than an automatic rejection, because a hard knock-out on employment status can fall
 *       disproportionately on some groups and ignores non-wage income.</li>
 *   <li>If the ML model is unavailable the application goes to a human, never to an automatic
 *       decision made on partial information.</li>
 * </ul>
 * Thresholds are illustrative, loosely based on common agency guidelines; they are not underwriting advice.
 */
public final class DefaultLendingRules {

    public static final String VERSION = "mortgage-v1";

    private DefaultLendingRules() {
    }

    public static RuleEngine engine() {
        return new RuleEngine(VERSION, rules(), DecisionPolicy.DEFAULT);
    }

    public static List<Rule> rules() {
        return List.of(
                // ---- Knock-out rules -------------------------------------------------
                new Rule("KO_CREDIT_BELOW_580", "Credit score below 580 is declined",
                        cmp(Field.CREDIT_SCORE, Operator.LESS_THAN, 580),
                        List.of(new AddReasonAction("Credit score below minimum of 580"),
                                new SetDecisionAction(Decision.REJECT)),
                        1, true),
                new Rule("KO_DTI_ABOVE_50", "Debt-to-income above 50% is declined",
                        cmp(Field.DEBT_TO_INCOME, Operator.GREATER_THAN, 0.50),
                        List.of(new AddReasonAction("Debt-to-income ratio above 50%"),
                                new SetDecisionAction(Decision.REJECT)),
                        2, true),
                new Rule("KO_LTV_ABOVE_LIMIT",
                        "Loan-to-value above 105%, or above 100% for programs other than VA and USDA",
                        new OrCondition(List.of(
                                cmp(Field.LOAN_TO_VALUE, Operator.GREATER_THAN, 1.05),
                                new AndCondition(List.of(
                                        cmp(Field.LOAN_TO_VALUE, Operator.GREATER_THAN, 1.00),
                                        cmp(Field.LOAN_TYPE, Operator.NOT_EQUALS, LoanType.VA),
                                        cmp(Field.LOAN_TYPE, Operator.NOT_EQUALS, LoanType.USDA_RHS))))),
                        List.of(new AddReasonAction("Requested amount exceeds the loan program's limit for this property value"),
                                new SetDecisionAction(Decision.REJECT)),
                        3, true),
                new Rule("REVIEW_UNEMPLOYED", "Unemployed applicants go to a human reviewer, not auto-decline",
                        cmp(Field.EMPLOYMENT_STATUS, Operator.EQUALS, EmploymentStatus.UNEMPLOYED),
                        List.of(new AddReasonAction("No current employment income reported; needs income verification"),
                                new SetDecisionAction(Decision.REVIEW)),
                        5, false),
                new Rule("REVIEW_MODEL_UNAVAILABLE", "No automated decision without the risk model; route to a human",
                        cmp(Field.MODEL_APPROVAL_PROBABILITY, Operator.IS_MISSING, null),
                        List.of(new AddReasonAction("Automated risk model unavailable; an underwriter will review this application"),
                                new SetDecisionAction(Decision.REVIEW)),
                        6, false),

                // ---- Credit score -----------------------------------------------------
                new Rule("SCORE_CREDIT_EXCELLENT", "Credit score 740+",
                        cmp(Field.CREDIT_SCORE, Operator.GREATER_THAN_OR_EQUALS, 740),
                        List.of(new AddScoreAction(40)), 10, false),
                new Rule("SCORE_CREDIT_GOOD", "Credit score 670-739",
                        between(Field.CREDIT_SCORE, 670, 740),
                        List.of(new AddScoreAction(25)), 11, false),
                new Rule("SCORE_CREDIT_FAIR", "Credit score 580-669",
                        between(Field.CREDIT_SCORE, 580, 670),
                        List.of(new AddScoreAction(10), new AddReasonAction("Credit score in fair range (580-669)")),
                        12, false),

                // ---- Debt-to-income ---------------------------------------------------
                new Rule("SCORE_DTI_LOW", "Debt-to-income at or below 36%",
                        cmp(Field.DEBT_TO_INCOME, Operator.LESS_THAN_OR_EQUALS, 0.36),
                        List.of(new AddScoreAction(25)), 20, false),
                new Rule("SCORE_DTI_MODERATE", "Debt-to-income between 36% and 43%",
                        new AndCondition(List.of(
                                cmp(Field.DEBT_TO_INCOME, Operator.GREATER_THAN, 0.36),
                                cmp(Field.DEBT_TO_INCOME, Operator.LESS_THAN_OR_EQUALS, 0.43))),
                        List.of(new AddScoreAction(10)), 21, false),
                new Rule("FLAG_DTI_HIGH", "Debt-to-income above 43%",
                        cmp(Field.DEBT_TO_INCOME, Operator.GREATER_THAN, 0.43),
                        List.of(new AddReasonAction("Debt-to-income ratio above 43%")), 22, false),

                // ---- Payment history --------------------------------------------------
                new Rule("SCORE_NO_LATE_PAYMENTS", "No recent late payments",
                        cmp(Field.HAS_LATE_PAYMENTS, Operator.EQUALS, false),
                        List.of(new AddScoreAction(15)), 30, false),
                new Rule("PENALTY_LATE_PAYMENTS", "Recent late payments",
                        cmp(Field.HAS_LATE_PAYMENTS, Operator.EQUALS, true),
                        List.of(new AddScoreAction(-15), new AddReasonAction("Recent late payments on credit history")),
                        31, false),

                // ---- Loan-to-value ----------------------------------------------------
                new Rule("SCORE_LTV_80_OR_LESS", "Loan-to-value at or below 80% (20%+ down, no mortgage insurance)",
                        cmp(Field.LOAN_TO_VALUE, Operator.LESS_THAN_OR_EQUALS, 0.80),
                        List.of(new AddScoreAction(20)), 40, false),
                new Rule("SCORE_LTV_80_TO_95", "Loan-to-value above 80% up to 95%",
                        new AndCondition(List.of(
                                cmp(Field.LOAN_TO_VALUE, Operator.GREATER_THAN, 0.80),
                                cmp(Field.LOAN_TO_VALUE, Operator.LESS_THAN_OR_EQUALS, 0.95))),
                        List.of(new AddScoreAction(10)), 41, false),
                new Rule("FLAG_LTV_ABOVE_95", "Loan-to-value above 95%",
                        cmp(Field.LOAN_TO_VALUE, Operator.GREATER_THAN, 0.95),
                        List.of(new AddReasonAction("Down payment below 5% of the property value")), 42, false),

                // ---- ML model (HMDA-trained; never sees protected characteristics) ----
                new Rule("SCORE_MODEL_STRONG", "Model approval probability 85%+",
                        cmp(Field.MODEL_APPROVAL_PROBABILITY, Operator.GREATER_THAN_OR_EQUALS, 0.85),
                        List.of(new AddScoreAction(30)), 50, false),
                new Rule("SCORE_MODEL_MODERATE", "Model approval probability 60-85%",
                        between(Field.MODEL_APPROVAL_PROBABILITY, 0.60, 0.85),
                        List.of(new AddScoreAction(10)), 51, false),
                new Rule("FLAG_MODEL_WEAK", "Model approval probability below 60%",
                        cmp(Field.MODEL_APPROVAL_PROBABILITY, Operator.LESS_THAN, 0.60),
                        List.of(new AddScoreAction(-10), new AddReasonAction(
                                "Risk model found elevated risk for the requested amount relative to income, debt and property value")),
                        52, false)
        );
    }

    private static ComparisonCondition cmp(Field field, Operator op, Object value) {
        return new ComparisonCondition(field, op, value);
    }

    /** lowInclusive &lt;= field &lt; highExclusive */
    private static AndCondition between(Field field, Number lowInclusive, Number highExclusive) {
        return new AndCondition(List.of(
                cmp(field, Operator.GREATER_THAN_OR_EQUALS, lowInclusive),
                cmp(field, Operator.LESS_THAN, highExclusive)));
    }
}
