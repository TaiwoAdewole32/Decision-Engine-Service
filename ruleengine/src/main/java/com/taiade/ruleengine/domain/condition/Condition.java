package com.taiade.ruleengine.domain.condition;

import com.taiade.ruleengine.domain.model.CaseData;

import java.util.Set;

public interface Condition {

    boolean evaluate(CaseData data);

    String explain(CaseData data);

    /** Every CaseData field this condition (and any nested condition) reads. Used by the fairness linter. */
    Set<ComparisonCondition.Field> referencedFields();
}
