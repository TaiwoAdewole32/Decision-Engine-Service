package com.taiade.ruleengine.domain.condition;

import com.taiade.ruleengine.domain.model.CaseData;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * AndCondition means all conditions must be true for the overall condition to be true.
 * Ex: age >= 18 AND income >= 50000
 */
public class AndCondition implements Condition {
    private final List<Condition> conditions;

    public AndCondition(List<Condition> conditions) {
        this.conditions = List.copyOf(conditions);
    }

    @Override
    public boolean evaluate(CaseData data) {
        for (Condition condition : conditions) {
            if (!condition.evaluate(data)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String explain(CaseData data) {
        StringBuilder explanation = new StringBuilder("AND Condition:\n");
        for (Condition condition : conditions) {
            explanation.append(" - ").append(condition.explain(data)).append("\n");
        }
        return explanation.toString();
    }

    @Override
    public Set<ComparisonCondition.Field> referencedFields() {
        Set<ComparisonCondition.Field> fields = EnumSet.noneOf(ComparisonCondition.Field.class);
        conditions.forEach(c -> fields.addAll(c.referencedFields()));
        return fields;
    }
}
