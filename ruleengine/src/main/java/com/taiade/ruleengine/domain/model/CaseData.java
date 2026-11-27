package com.taiade.ruleengine.domain.model;

/**
 * CaseData is the ONLY input the rule engine can see.
 *
 * <p>Design decision: protected characteristics (race, ethnicity, sex) are deliberately
 * NOT part of this class. They live in {@link ApplicantDemographics}, which is stored next to
 * the decision for auditing but is never passed to the engine. Because rules can only read
 * fields exposed through {@code ComparisonCondition.Field}, no rule can be written that keys
 * off a protected attribute directly.
 */
public class CaseData {

    private final String applicantID;
    private final Integer age;
    private final Integer income;
    private final Integer creditScore;
    private final Double debtToIncome;
    private final Boolean hasLatePayments;
    private final Integer requestedAmount;
    private final LoanPurpose loanPurpose;
    private final EmploymentStatus employmentStatus;

    public CaseData(String applicantID, Integer age, Integer income, Integer creditScore,
                    Double debtToIncome, Boolean hasLatePayments, Integer requestedAmount) {
        this(applicantID, age, income, creditScore, debtToIncome, hasLatePayments, requestedAmount, null, null);
    }

    public CaseData(String applicantID, Integer age, Integer income, Integer creditScore,
                    Double debtToIncome, Boolean hasLatePayments, Integer requestedAmount,
                    LoanPurpose loanPurpose, EmploymentStatus employmentStatus) {
        this.applicantID = applicantID;
        this.age = age;
        this.income = income;
        this.creditScore = creditScore;
        this.debtToIncome = debtToIncome;
        this.hasLatePayments = hasLatePayments;
        this.requestedAmount = requestedAmount;
        this.loanPurpose = loanPurpose;
        this.employmentStatus = employmentStatus;
    }

    public String getApplicantId() { return applicantID; }
    public Integer getAge() { return age; }
    public Integer getIncome() { return income; }
    public Integer getCreditScore() { return creditScore; }
    public Double getDebtToIncome() { return debtToIncome; }
    public Boolean getHasLatePayments() { return hasLatePayments; }
    public Integer getRequestedAmount() { return requestedAmount; }
    public LoanPurpose getLoanPurpose() { return loanPurpose; }
    public EmploymentStatus getEmploymentStatus() { return employmentStatus; }

    /** Derived feature: requested amount as a fraction of annual income. Null if income is 0 or missing. */
    public Double getLoanToIncome() {
        if (income == null || income == 0 || requestedAmount == null) {
            return null;
        }
        return requestedAmount / (double) income;
    }
}
