package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.TraceEntry;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param reasons factors that hurt the application; on a REJECT these are the adverse-action reasons
 * @param modelVersion ML model that scored the application, or null if the model was unavailable
 * @param modelApprovalProbability that model's approval probability, or null if unavailable
 */
public record DecisionResponse(
        UUID id,
        String applicantId,
        Decision decision,
        int score,
        List<String> reasons,
        List<String> matchedRuleIds,
        List<TraceEntry> trace,
        String ruleSetVersion,
        String modelVersion,
        Double modelApprovalProbability,
        Instant decidedAt
) {
}
