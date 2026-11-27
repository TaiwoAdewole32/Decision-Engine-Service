package com.taiade.ruleengine.scoring;

import com.taiade.ruleengine.domain.model.CaseData;

/**
 * Wire format for POST /v1/score on the ML service. Field names match its Pydantic contract
 * (see {@code contracts/score-request.example.json}).
 *
 * <p>This type has no field for race, ethnicity, sex, age or location, so demographics cannot be
 * sent to the model by mistake. {@code ProtectedAttributeFirewallTest} checks this.
 */
public record MlScoreRequest(
        Integer loanAmount,
        Integer income,
        Double debtToIncomeRatio,
        Double loanToValueRatio,
        Integer propertyValue,
        Integer loanTermMonths,
        String loanType,
        String loanPurpose
) {
    public static MlScoreRequest from(CaseData c) {
        return new MlScoreRequest(
                c.getRequestedAmount(),
                c.getIncome(),
                c.getDebtToIncome(),
                c.getLoanToValue(),
                c.getPropertyValue(),
                c.getLoanTermMonths(),
                c.getLoanType() == null ? null : c.getLoanType().name(),
                c.getLoanPurpose() == null ? null : c.getLoanPurpose().name());
    }
}
