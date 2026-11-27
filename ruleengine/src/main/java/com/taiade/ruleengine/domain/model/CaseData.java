package com.taiade.ruleengine.domain.model;

/**
 * CaseData is the ONLY input the rule engine can see.
 *
 * <p>Design decision: protected characteristics (race, ethnicity, sex) are deliberately
 * NOT part of this class. They live in {@link ApplicantDemographics}, which is stored next to
 * the decision for auditing but is never passed to the engine. Because rules can only read
 * fields exposed through {@code ComparisonCondition.Field}, no rule can be written that keys
 * off a protected attribute directly.
 *
 * <p>Immutable. Build with {@link #builder()}; the ML score is attached afterwards with
 * {@link #withModelApprovalProbability(Double)}, which returns a copy.
 */
public final class CaseData {

    private final String applicantId;
    private final Integer age;
    private final Integer income;
    private final Integer creditScore;
    private final Double debtToIncome;
    private final Boolean hasLatePayments;
    private final Integer requestedAmount;
    private final Integer propertyValue;
    private final Integer loanTermMonths;
    private final LoanPurpose loanPurpose;
    private final LoanType loanType;
    private final EmploymentStatus employmentStatus;
    private final Double modelApprovalProbability;

    private CaseData(Builder b) {
        this.applicantId = b.applicantId;
        this.age = b.age;
        this.income = b.income;
        this.creditScore = b.creditScore;
        this.debtToIncome = b.debtToIncome;
        this.hasLatePayments = b.hasLatePayments;
        this.requestedAmount = b.requestedAmount;
        this.propertyValue = b.propertyValue;
        this.loanTermMonths = b.loanTermMonths;
        this.loanPurpose = b.loanPurpose;
        this.loanType = b.loanType;
        this.employmentStatus = b.employmentStatus;
        this.modelApprovalProbability = b.modelApprovalProbability;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Copy with the ML model's approval probability attached (null means the model was unavailable). */
    public CaseData withModelApprovalProbability(Double probability) {
        return toBuilder().modelApprovalProbability(probability).build();
    }

    public Builder toBuilder() {
        return new Builder()
                .applicantId(applicantId).age(age).income(income).creditScore(creditScore)
                .debtToIncome(debtToIncome).hasLatePayments(hasLatePayments).requestedAmount(requestedAmount)
                .propertyValue(propertyValue).loanTermMonths(loanTermMonths).loanPurpose(loanPurpose)
                .loanType(loanType).employmentStatus(employmentStatus)
                .modelApprovalProbability(modelApprovalProbability);
    }

    public String getApplicantId() { return applicantId; }
    public Integer getAge() { return age; }
    public Integer getIncome() { return income; }
    public Integer getCreditScore() { return creditScore; }
    public Double getDebtToIncome() { return debtToIncome; }
    public Boolean getHasLatePayments() { return hasLatePayments; }
    public Integer getRequestedAmount() { return requestedAmount; }
    public Integer getPropertyValue() { return propertyValue; }
    public Integer getLoanTermMonths() { return loanTermMonths; }
    public LoanPurpose getLoanPurpose() { return loanPurpose; }
    public LoanType getLoanType() { return loanType; }
    public EmploymentStatus getEmploymentStatus() { return employmentStatus; }
    public Double getModelApprovalProbability() { return modelApprovalProbability; }

    /** Derived feature: requested amount as a fraction of annual income. Null if income is 0 or missing. */
    public Double getLoanToIncome() {
        return ratio(requestedAmount, income);
    }

    /** Derived feature: requested amount as a fraction of the property value. Null if value is 0 or missing. */
    public Double getLoanToValue() {
        return ratio(requestedAmount, propertyValue);
    }

    private static Double ratio(Integer numerator, Integer denominator) {
        if (numerator == null || denominator == null || denominator == 0) {
            return null;
        }
        return numerator / (double) denominator;
    }

    public static final class Builder {
        private String applicantId;
        private Integer age;
        private Integer income;
        private Integer creditScore;
        private Double debtToIncome;
        private Boolean hasLatePayments;
        private Integer requestedAmount;
        private Integer propertyValue;
        private Integer loanTermMonths;
        private LoanPurpose loanPurpose;
        private LoanType loanType;
        private EmploymentStatus employmentStatus;
        private Double modelApprovalProbability;

        private Builder() {
        }

        public Builder applicantId(String v) { applicantId = v; return this; }
        public Builder age(Integer v) { age = v; return this; }
        public Builder income(Integer v) { income = v; return this; }
        public Builder creditScore(Integer v) { creditScore = v; return this; }
        public Builder debtToIncome(Double v) { debtToIncome = v; return this; }
        public Builder hasLatePayments(Boolean v) { hasLatePayments = v; return this; }
        public Builder requestedAmount(Integer v) { requestedAmount = v; return this; }
        public Builder propertyValue(Integer v) { propertyValue = v; return this; }
        public Builder loanTermMonths(Integer v) { loanTermMonths = v; return this; }
        public Builder loanPurpose(LoanPurpose v) { loanPurpose = v; return this; }
        public Builder loanType(LoanType v) { loanType = v; return this; }
        public Builder employmentStatus(EmploymentStatus v) { employmentStatus = v; return this; }
        public Builder modelApprovalProbability(Double v) { modelApprovalProbability = v; return this; }

        public CaseData build() {
            return new CaseData(this);
        }
    }
}
