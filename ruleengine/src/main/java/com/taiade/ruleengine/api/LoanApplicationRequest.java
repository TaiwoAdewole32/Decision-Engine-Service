package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.model.ApplicantDemographics;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Request body for POST /api/v1/decisions.
 *
 * <p>{@code demographics} is optional and self-reported. It is persisted for the fairness audit
 * only; {@link #toCaseData()} drops it, so the rule engine never sees it.
 */
public record LoanApplicationRequest(
        @NotBlank String applicantId,
        @NotNull @Min(18) @Max(120) Integer age,
        @NotNull @PositiveOrZero Integer income,
        @NotNull @Min(300) @Max(850) Integer creditScore,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double debtToIncome,
        @NotNull Boolean hasLatePayments,
        @NotNull @Positive Integer requestedAmount,
        @NotNull LoanPurpose loanPurpose,
        @NotNull EmploymentStatus employmentStatus,
        ApplicantDemographics demographics
) {
    public CaseData toCaseData() {
        return new CaseData(applicantId, age, income, creditScore, debtToIncome, hasLatePayments,
                requestedAmount, loanPurpose, employmentStatus);
    }

    public ApplicantDemographics demographicsOrDefault() {
        return demographics == null ? ApplicantDemographics.notProvided() : demographics;
    }
}
