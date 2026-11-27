package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.model.ApplicantDemographics;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Request body for POST /api/v1/decisions: a mortgage application.
 *
 * <p>Loan-to-value is derived from {@code requestedAmount / propertyValue} rather than accepted from
 * the client, so it can never disagree with the amounts it is based on.
 *
 * <p>{@code demographics} is optional and self-reported. It is persisted for the fairness audit
 * only; {@link #toCaseData()} drops it, so neither the rule engine nor the ML model ever sees it.
 */
public record LoanApplicationRequest(
        @NotBlank String applicantId,
        @NotNull @Min(18) @Max(120) Integer age,
        @NotNull @PositiveOrZero Integer income,
        @NotNull @Min(300) @Max(850) Integer creditScore,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double debtToIncome,
        @NotNull Boolean hasLatePayments,
        @NotNull @Positive Integer requestedAmount,
        @NotNull @Positive Integer propertyValue,
        @NotNull @Min(60) @Max(480) Integer loanTermMonths,
        @NotNull LoanPurpose loanPurpose,
        @NotNull LoanType loanType,
        @NotNull EmploymentStatus employmentStatus,
        ApplicantDemographics demographics
) {
    public CaseData toCaseData() {
        return CaseData.builder()
                .applicantId(applicantId).age(age).income(income).creditScore(creditScore)
                .debtToIncome(debtToIncome).hasLatePayments(hasLatePayments).requestedAmount(requestedAmount)
                .propertyValue(propertyValue).loanTermMonths(loanTermMonths).loanPurpose(loanPurpose)
                .loanType(loanType).employmentStatus(employmentStatus)
                .build();
    }

    public ApplicantDemographics demographicsOrDefault() {
        return demographics == null ? ApplicantDemographics.notProvided() : demographics;
    }
}
