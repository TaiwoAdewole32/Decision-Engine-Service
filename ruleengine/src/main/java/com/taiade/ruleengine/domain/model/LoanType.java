package com.taiade.ruleengine.domain.model;

/**
 * Mortgage program, as reported under HMDA. Government-backed VA and USDA loans allow financing at or
 * slightly above the property value, so loan-to-value limits depend on the type.
 */
public enum LoanType {
    CONVENTIONAL,
    FHA,
    VA,
    USDA_RHS
}
