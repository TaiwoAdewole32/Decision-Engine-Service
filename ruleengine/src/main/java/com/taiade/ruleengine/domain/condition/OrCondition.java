package com.taiade.ruleengine.domain.condition;

import com.taiade.ruleengine.domain.model.CaseData;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * OrCondition evaluates to true if any of the contained conditions evaluate to true.
 * Ex: (age >= 18) OR (creditScore > 700)
 */
public class OrCondition implements Condition {

    private final List<Condition> conditions;

    public OrCondition(List<Condition> conditions) {
        this.conditions = List.copyOf(conditions);
    }

    @Override
    public boolean evaluate(CaseData data) {
        for (Condition condition : conditions) {
            if (condition.evaluate(data)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String explain(CaseData data) {
        StringBuilder sb = new StringBuilder("OR condition:\n");
        for (Condition condition : conditions) {
            sb.append(" - ").append(condition.explain(data)).append("\n");
        }
        return sb.toString();
    }

    @Override
    public Set<ComparisonCondition.Field> referencedFields() {
        Set<ComparisonCondition.Field> fields = EnumSet.noneOf(ComparisonCondition.Field.class);
        conditions.forEach(c -> fields.addAll(c.referencedFields()));
        return fields;
    }
}
