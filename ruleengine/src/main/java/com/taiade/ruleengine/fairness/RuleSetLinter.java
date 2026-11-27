package com.taiade.ruleengine.fairness;

import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.rule.Rule;

import java.util.ArrayList;
import java.util.List;

/**
 * Static check that runs over a rule set before it is used. Flags any rule that reads a field
 * marked {@link Field#isSensitive() sensitive} (protected or regulated under ECOA, e.g. age), so a
 * reviewer has to consciously justify it.
 */
public final class RuleSetLinter {

    private RuleSetLinter() {
    }

    public static List<String> lint(List<Rule> rules) {
        List<String> warnings = new ArrayList<>();
        for (Rule rule : rules) {
            for (Field field : rule.getCondition().referencedFields()) {
                if (field.isSensitive()) {
                    warnings.add("Rule '" + rule.getId() + "' reads sensitive field " + field
                            + "; ECOA restricts how this may be used in credit decisions. Justify or remove it.");
                }
            }
        }
        return warnings;
    }
}
