package com.taiade.ruleengine.domain.rule;

import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.DecisionResult;
import com.taiade.ruleengine.domain.model.TraceEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Evaluates rules in priority order (lowest first) against a {@link CaseData}.
 *
 * <p>Every evaluated rule is recorded in the trace, matched or not, so any decision can be
 * reconstructed and explained later. If no rule sets the decision explicitly, the
 * {@link DecisionPolicy} converts the final score into APPROVE / REVIEW / REJECT.
 */
public class RuleEngine {

    private final String version;
    private final List<Rule> rules;
    private final DecisionPolicy policy;

    public RuleEngine(List<Rule> rules) {
        this("unversioned", rules, DecisionPolicy.DEFAULT);
    }

    public RuleEngine(String version, List<Rule> rules, DecisionPolicy policy) {
        this.version = version;
        // Copy before sorting: callers often pass List.of(...), which is immutable.
        List<Rule> sorted = new ArrayList<>(rules);
        sorted.sort(Comparator.comparingInt(Rule::getPriority));
        this.rules = List.copyOf(sorted);
        this.policy = policy;
    }

    public String getVersion() { return version; }
    public List<Rule> getRules() { return rules; }
    public DecisionPolicy getPolicy() { return policy; }

    public DecisionResult evaluate(CaseData data) {
        DecisionContext context = new DecisionContext();
        for (Rule rule : rules) {
            boolean matched = rule.matches(data);
            context.addTrace(new TraceEntry(rule.getId(), matched, rule.getCondition().explain(data)));
            if (!matched) {
                continue;
            }
            rule.applyActions(context);
            context.addMatchedRulesID(rule.getId());
            if (rule.isStopOnMatch()) {
                break;
            }
        }

        if (context.getDecision() == null) {
            context.setDecision(policy.decide(context.getScore()));
        }

        return new DecisionResult(
                context.getDecision(),
                context.getScore(),
                context.getReasons(),
                context.getMatchedRulesIDs(),
                context.getTrace());
    }
}
