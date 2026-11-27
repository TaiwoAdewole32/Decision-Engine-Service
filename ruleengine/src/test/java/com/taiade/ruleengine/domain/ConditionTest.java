package com.taiade.ruleengine.domain;

import com.taiade.ruleengine.domain.condition.*;
import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConditionTest {

    private final CaseData data = CaseData.builder()
            .applicantId("applicant123").age(30).income(60000).creditScore(720).debtToIncome(0.35)
            .hasLatePayments(false).requestedAmount(15000).propertyValue(20000).loanTermMonths(360)
            .loanPurpose(LoanPurpose.HOME_PURCHASE).loanType(LoanType.FHA).employmentStatus(EmploymentStatus.EMPLOYED)
            .build();

    @Test
    void comparisonOperators() {
        assertTrue(new ComparisonCondition(Field.AGE, Operator.EQUALS, 30).evaluate(data));
        assertTrue(new ComparisonCondition(Field.CREDIT_SCORE, Operator.GREATER_THAN, 700).evaluate(data));
        assertTrue(new ComparisonCondition(Field.DEBT_TO_INCOME, Operator.LESS_THAN_OR_EQUALS, 0.4).evaluate(data));
        assertFalse(new ComparisonCondition(Field.INCOME, Operator.LESS_THAN, 50000).evaluate(data));
        assertTrue(new ComparisonCondition(Field.HAS_LATE_PAYMENTS, Operator.EQUALS, false).evaluate(data));
        assertFalse(new ComparisonCondition(Field.REQUESTED_AMOUNT, Operator.GREATER_THAN_OR_EQUALS, 20000).evaluate(data));
        assertTrue(new ComparisonCondition(Field.APPLICANT_ID, Operator.CONTAINS, "123").evaluate(data));
        assertTrue(new ComparisonCondition(Field.APPLICANT_ID, Operator.NOT_CONTAINS, "9").evaluate(data));
        assertTrue(new ComparisonCondition(Field.AGE, Operator.NOT_EQUALS, 25).evaluate(data));
    }

    @Test
    void equalsComparesNumbersByValueAndEnumsByName() {
        assertTrue(new ComparisonCondition(Field.AGE, Operator.EQUALS, 30.0).evaluate(data));
        assertTrue(new ComparisonCondition(Field.LOAN_PURPOSE, Operator.EQUALS, LoanPurpose.HOME_PURCHASE).evaluate(data));
        assertTrue(new ComparisonCondition(Field.LOAN_PURPOSE, Operator.EQUALS, "HOME_PURCHASE").evaluate(data));
        assertTrue(new ComparisonCondition(Field.LOAN_TYPE, Operator.NOT_EQUALS, LoanType.VA).evaluate(data));
    }

    @Test
    void derivedLoanToIncomeAndLoanToValue() {
        assertEquals(0.25, data.getLoanToIncome(), 1e-9);
        assertEquals(0.75, data.getLoanToValue(), 1e-9);
        assertTrue(new ComparisonCondition(Field.LOAN_TO_INCOME, Operator.LESS_THAN, 0.3).evaluate(data));
        assertTrue(new ComparisonCondition(Field.LOAN_TO_VALUE, Operator.LESS_THAN_OR_EQUALS, 0.80).evaluate(data));

        CaseData zeroes = data.toBuilder().income(0).propertyValue(0).build();
        assertNull(zeroes.getLoanToIncome());
        assertNull(zeroes.getLoanToValue());
        assertFalse(new ComparisonCondition(Field.LOAN_TO_INCOME, Operator.LESS_THAN, 1).evaluate(zeroes));
    }

    @Test
    void isMissingMatchesOnlyNullValues() {
        Condition noScore = new ComparisonCondition(Field.MODEL_APPROVAL_PROBABILITY, Operator.IS_MISSING, null);
        assertTrue(noScore.evaluate(data));
        assertFalse(noScore.evaluate(data.withModelApprovalProbability(0.9)));
        assertEquals("Checked MODEL_APPROVAL_PROBABILITY IS_MISSING (actual value: null)", noScore.explain(data));
    }

    @Test
    void withModelApprovalProbabilityReturnsACopy() {
        CaseData scored = data.withModelApprovalProbability(0.42);
        assertNull(data.getModelApprovalProbability());
        assertEquals(0.42, scored.getModelApprovalProbability());
        assertEquals(data.getCreditScore(), scored.getCreditScore());
    }

    @Test
    void explainIncludesActualValue() {
        assertEquals("Checked AGE EQUALS 30 (actual value: 30)",
                new ComparisonCondition(Field.AGE, Operator.EQUALS, 30).explain(data));
        assertEquals("Checked CREDIT_SCORE GREATER_THAN 700 (actual value: 720)",
                new ComparisonCondition(Field.CREDIT_SCORE, Operator.GREATER_THAN, 700).explain(data));
    }

    @Test
    void notCondition() {
        Condition not = new NotCondition(new ComparisonCondition(Field.AGE, Operator.EQUALS, 30));
        assertFalse(not.evaluate(data));
        assertEquals("NOT (Checked AGE EQUALS 30 (actual value: 30))", not.explain(data));
        assertTrue(new NotCondition(new ComparisonCondition(Field.INCOME, Operator.LESS_THAN, 50000)).evaluate(data));
    }

    @Test
    void orCondition() {
        Condition young = new ComparisonCondition(Field.AGE, Operator.LESS_THAN, 25);
        Condition richer = new ComparisonCondition(Field.INCOME, Operator.GREATER_THAN, 50000);
        Condition lowCredit = new ComparisonCondition(Field.CREDIT_SCORE, Operator.LESS_THAN, 700);
        assertTrue(new OrCondition(List.of(young, richer)).evaluate(data));
        assertFalse(new OrCondition(List.of(young, lowCredit)).evaluate(data));
        assertEquals("OR condition:\n - Checked AGE LESS_THAN 25 (actual value: 30)\n - Checked INCOME GREATER_THAN 50000 (actual value: 60000)\n",
                new OrCondition(List.of(young, richer)).explain(data));
    }

    @Test
    void andCondition() {
        Condition older = new ComparisonCondition(Field.AGE, Operator.GREATER_THAN, 25);
        Condition richer = new ComparisonCondition(Field.INCOME, Operator.GREATER_THAN, 50000);
        Condition lowCredit = new ComparisonCondition(Field.CREDIT_SCORE, Operator.LESS_THAN, 700);
        assertTrue(new AndCondition(List.of(older, richer)).evaluate(data));
        assertFalse(new AndCondition(List.of(older, lowCredit)).evaluate(data));
    }

    @Test
    void referencedFieldsWalksNestedConditions() {
        Condition c = new AndCondition(List.of(
                new ComparisonCondition(Field.INCOME, Operator.GREATER_THAN, 1),
                new NotCondition(new OrCondition(List.of(
                        new ComparisonCondition(Field.AGE, Operator.LESS_THAN, 25),
                        new ComparisonCondition(Field.CREDIT_SCORE, Operator.LESS_THAN, 600))))));
        assertEquals(EnumSet.of(Field.INCOME, Field.AGE, Field.CREDIT_SCORE), c.referencedFields());
    }

    @Test
    void nullFieldNeverMatches() {
        CaseData missing = data.toBuilder().loanPurpose(null).build();
        assertFalse(new ComparisonCondition(Field.LOAN_PURPOSE, Operator.EQUALS, "HOME_PURCHASE").evaluate(missing));
        assertFalse(new ComparisonCondition(Field.LOAN_PURPOSE, Operator.NOT_EQUALS, "REFINANCE").evaluate(missing));
    }
}
