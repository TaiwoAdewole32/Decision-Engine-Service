package com.taiade.ruleengine.domain.model;

/** Mortgage purposes covered by the engine. Names match the HMDA-trained ML service's contract. */
public enum LoanPurpose {
    HOME_PURCHASE,
    REFINANCE,
    CASH_OUT_REFINANCE
}
