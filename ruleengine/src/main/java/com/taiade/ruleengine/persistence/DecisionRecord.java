package com.taiade.ruleengine.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One persisted decision. Inputs, outputs, rule-set version and (separately) the applicant's
 * self-reported demographics are stored together so any decision can be replayed and audited.
 * Enums are stored as their names in VARCHAR columns.
 */
@Entity
@Table(name = "decision")
public class DecisionRecord {

    @Id
    private UUID id;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    @Column(name = "rule_set_version", nullable = false, length = 50)
    private String ruleSetVersion;

    // ---- inputs the engine saw ----
    @Column(name = "applicant_id", nullable = false, length = 100)
    private String applicantId;
    @Column(name = "age", nullable = false)
    private int age;
    @Column(name = "income", nullable = false)
    private int income;
    @Column(name = "credit_score", nullable = false)
    private int creditScore;
    @Column(name = "debt_to_income", nullable = false)
    private double debtToIncome;
    @Column(name = "has_late_payments", nullable = false)
    private boolean hasLatePayments;
    @Column(name = "requested_amount", nullable = false)
    private int requestedAmount;
    @Column(name = "loan_purpose", nullable = false, length = 40)
    private String loanPurpose;
    @Column(name = "employment_status", nullable = false, length = 40)
    private String employmentStatus;
    @Column(name = "property_value")
    private Integer propertyValue;
    @Column(name = "loan_type", length = 20)
    private String loanType;
    @Column(name = "loan_term_months")
    private Integer loanTermMonths;

    // ---- ML model (null when the service was unavailable) ----
    @Column(name = "model_version", length = 100)
    private String modelVersion;
    @Column(name = "model_approval_probability")
    private Double modelApprovalProbability;

    // ---- outputs ----
    @Column(name = "outcome", nullable = false, length = 10)
    private String outcome;
    @Column(name = "score", nullable = false)
    private int score;

    @ElementCollection
    @CollectionTable(name = "decision_reason", joinColumns = @JoinColumn(name = "decision_id"))
    @OrderColumn(name = "position")
    @Column(name = "reason", nullable = false, length = 500)
    private List<String> reasons = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "decision_matched_rule", joinColumns = @JoinColumn(name = "decision_id"))
    @OrderColumn(name = "position")
    @Column(name = "rule_id", nullable = false, length = 100)
    private List<String> matchedRuleIds = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "decision_trace", joinColumns = @JoinColumn(name = "decision_id"))
    @OrderColumn(name = "position")
    private List<TraceEntryEmbeddable> trace = new ArrayList<>();

    // ---- audit-only: never read by the engine ----
    @Column(name = "race_ethnicity", nullable = false, length = 60)
    private String raceEthnicity;
    @Column(name = "sex", nullable = false, length = 20)
    private String sex;

    protected DecisionRecord() {
    }

    public DecisionRecord(UUID id, Instant decidedAt, String ruleSetVersion,
                          String applicantId, int age, int income, int creditScore, double debtToIncome,
                          boolean hasLatePayments, int requestedAmount, String loanPurpose, String employmentStatus,
                          String outcome, int score, List<String> reasons, List<String> matchedRuleIds,
                          List<TraceEntryEmbeddable> trace, String raceEthnicity, String sex) {
        this.id = id;
        this.decidedAt = decidedAt;
        this.ruleSetVersion = ruleSetVersion;
        this.applicantId = applicantId;
        this.age = age;
        this.income = income;
        this.creditScore = creditScore;
        this.debtToIncome = debtToIncome;
        this.hasLatePayments = hasLatePayments;
        this.requestedAmount = requestedAmount;
        this.loanPurpose = loanPurpose;
        this.employmentStatus = employmentStatus;
        this.outcome = outcome;
        this.score = score;
        this.reasons = new ArrayList<>(reasons);
        this.matchedRuleIds = new ArrayList<>(matchedRuleIds);
        this.trace = new ArrayList<>(trace);
        this.raceEthnicity = raceEthnicity;
        this.sex = sex;
    }

    /** Mortgage-specific inputs and the model score, kept out of the long constructor. */
    public DecisionRecord withMortgageDetails(Integer propertyValue, String loanType, Integer loanTermMonths,
                                              String modelVersion, Double modelApprovalProbability) {
        this.propertyValue = propertyValue;
        this.loanType = loanType;
        this.loanTermMonths = loanTermMonths;
        this.modelVersion = modelVersion;
        this.modelApprovalProbability = modelApprovalProbability;
        return this;
    }

    public Integer getPropertyValue() { return propertyValue; }
    public String getLoanType() { return loanType; }
    public Integer getLoanTermMonths() { return loanTermMonths; }
    public String getModelVersion() { return modelVersion; }
    public Double getModelApprovalProbability() { return modelApprovalProbability; }

    public UUID getId() { return id; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getRuleSetVersion() { return ruleSetVersion; }
    public String getApplicantId() { return applicantId; }
    public String getOutcome() { return outcome; }
    public int getScore() { return score; }
    public List<String> getReasons() { return reasons; }
    public List<String> getMatchedRuleIds() { return matchedRuleIds; }
    public List<TraceEntryEmbeddable> getTrace() { return trace; }
    public String getRaceEthnicity() { return raceEthnicity; }
    public String getSex() { return sex; }
}
