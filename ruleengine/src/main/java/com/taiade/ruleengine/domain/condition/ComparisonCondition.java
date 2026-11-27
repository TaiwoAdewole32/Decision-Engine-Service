package com.taiade.ruleengine.domain.condition;

import com.taiade.ruleengine.domain.model.CaseData;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;

/**
 * ComparisonCondition checks one field against one expected value using an operator.
 * Ex: age GREATER_THAN_OR_EQUALS 18, creditScore GREATER_THAN 700, hasLatePayments EQUALS false
 */
public class ComparisonCondition implements Condition {

    /**
     * The complete list of facts a rule is allowed to read. There is intentionally no field for
     * race, ethnicity or sex. {@code sensitive} marks fields that are protected or regulated under
     * the Equal Credit Opportunity Act (e.g. age) so the rule linter can warn when they are used.
     */
    public enum Field {
        APPLICANT_ID(CaseData::getApplicantId, false),
        AGE(CaseData::getAge, true),
        INCOME(CaseData::getIncome, false),
        CREDIT_SCORE(CaseData::getCreditScore, false),
        DEBT_TO_INCOME(CaseData::getDebtToIncome, false),
        HAS_LATE_PAYMENTS(CaseData::getHasLatePayments, false),
        REQUESTED_AMOUNT(CaseData::getRequestedAmount, false),
        PROPERTY_VALUE(CaseData::getPropertyValue, false),
        LOAN_TO_INCOME(CaseData::getLoanToIncome, false),
        LOAN_TO_VALUE(CaseData::getLoanToValue, false),
        LOAN_TERM_MONTHS(CaseData::getLoanTermMonths, false),
        LOAN_PURPOSE(CaseData::getLoanPurpose, false),
        LOAN_TYPE(CaseData::getLoanType, false),
        EMPLOYMENT_STATUS(CaseData::getEmploymentStatus, false),
        /** Approval probability from the HMDA-trained model; null when the ML service was unavailable. */
        MODEL_APPROVAL_PROBABILITY(CaseData::getModelApprovalProbability, false);

        private final Function<CaseData, Object> extractor;
        private final boolean sensitive;

        Field(Function<CaseData, Object> extractor, boolean sensitive) {
            this.extractor = extractor;
            this.sensitive = sensitive;
        }

        public Object extract(CaseData data) {
            return extractor.apply(data);
        }

        public boolean isSensitive() {
            return sensitive;
        }
    }

    private final Field field;
    private final Operator operator;
    private final Object expectedValue;

    public ComparisonCondition(Field field, Operator operator, Object expectedValue) {
        this.field = field;
        this.operator = operator;
        this.expectedValue = expectedValue;
    }

    @Override
    public boolean evaluate(CaseData caseData) {
        Object actualValue = field.extract(caseData);
        if (operator == Operator.IS_MISSING) {
            return actualValue == null;
        }
        if (actualValue == null) {
            return false;
        }

        return switch (operator) {
            case IS_MISSING -> false; // handled above

            case EQUALS -> valuesEqual(actualValue, expectedValue);
            case NOT_EQUALS -> !valuesEqual(actualValue, expectedValue);
            case GREATER_THAN -> compareNumbers(actualValue, expectedValue) > 0;
            case LESS_THAN -> compareNumbers(actualValue, expectedValue) < 0;
            case GREATER_THAN_OR_EQUALS -> compareNumbers(actualValue, expectedValue) >= 0;
            case LESS_THAN_OR_EQUALS -> compareNumbers(actualValue, expectedValue) <= 0;
            case CONTAINS -> compareStrings(actualValue, expectedValue);
            case NOT_CONTAINS -> !compareStrings(actualValue, expectedValue);
        };
    }

    @Override
    public String explain(CaseData caseData) {
        Object actualValue = field.extract(caseData);
        String expected = operator == Operator.IS_MISSING ? "" : " " + expectedValue;
        return "Checked " + field + " " + operator + expected + " (actual value: " + actualValue + ")";
    }

    @Override
    public Set<Field> referencedFields() {
        return EnumSet.of(field);
    }

    /** Numbers compare by value (so 30 equals 30.0); enums compare by name so "AUTO" matches LoanPurpose.AUTO. */
    private static boolean valuesEqual(Object actual, Object expected) {
        if (actual instanceof Number && expected instanceof Number) {
            return compareNumbers(actual, expected) == 0;
        }
        if (actual instanceof Enum<?> e && expected instanceof String s) {
            return e.name().equals(s);
        }
        return actual.equals(expected);
    }

    private static int compareNumbers(Object actual, Object expected) {
        if (!(actual instanceof Number) || !(expected instanceof Number)) {
            throw new IllegalArgumentException("Both actual and expected values must be numbers for comparison.");
        }
        return new BigDecimal(actual.toString()).compareTo(new BigDecimal(expected.toString()));
    }

    private static boolean compareStrings(Object actual, Object expected) {
        if (!(actual instanceof String a) || !(expected instanceof String e)) {
            throw new IllegalArgumentException("Both actual and expected values must be strings for CONTAINS operator.");
        }
        return a.contains(e);
    }
}
