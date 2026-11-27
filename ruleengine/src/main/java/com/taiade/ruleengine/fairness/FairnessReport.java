package com.taiade.ruleengine.fairness;

import java.util.List;

public record FairnessReport(
        String attribute,
        int totalDecisions,
        int minGroupSize,
        String referenceGroup,
        Double demographicParityGap,
        Status status,
        List<GroupStats> groups,
        List<String> findings
) {
    public enum Status { PASS, DISPARITY_DETECTED, INSUFFICIENT_DATA }

    public record GroupStats(
            String group,
            int total,
            int approved,
            int rejected,
            int review,
            double approvalRate,
            double reviewRate,
            Double adverseImpactRatio,
            boolean flagged,
            boolean sufficientData
    ) {
    }
}
