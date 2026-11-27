package com.taiade.ruleengine.fairness;

import com.taiade.ruleengine.domain.decision.Decision;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Measures whether outcomes differ across demographic groups, even though the engine never sees
 * group membership ("fairness through unawareness" is not enough: neutral-looking rules can still
 * produce unequal results through correlated features).
 *
 * <p>Metrics:
 * <ul>
 *   <li><b>Approval rate</b> per group.</li>
 *   <li><b>Adverse impact ratio (AIR)</b>: a group's approval rate divided by the approval rate of the
 *       most-approved group. Below 0.80 fails the "four-fifths rule" used by U.S. regulators as a
 *       screening threshold for disparate impact.</li>
 *   <li><b>Demographic parity gap</b>: highest approval rate minus lowest.</li>
 *   <li><b>Review rate</b> per group, because manual review is where human bias can creep back in.</li>
 * </ul>
 * Groups with fewer than {@code minGroupSize} decisions are reported but not scored, and the group
 * "NOT_PROVIDED" is never used as the reference group.
 */
public final class FairnessAuditor {

    public static final double FOUR_FIFTHS_THRESHOLD = 0.80;
    public static final String NOT_PROVIDED = "NOT_PROVIDED";

    private final int minGroupSize;

    public FairnessAuditor(int minGroupSize) {
        if (minGroupSize < 1) {
            throw new IllegalArgumentException("minGroupSize must be >= 1");
        }
        this.minGroupSize = minGroupSize;
    }

    /** A single decision, reduced to what the audit needs. */
    public record Observation(String group, Decision decision) {
    }

    public FairnessReport audit(String attribute, List<Observation> observations) {
        Map<String, int[]> counts = new LinkedHashMap<>(); // [total, approved, rejected, review]
        for (Observation o : observations) {
            int[] c = counts.computeIfAbsent(o.group() == null ? NOT_PROVIDED : o.group(), g -> new int[4]);
            c[0]++;
            switch (o.decision()) {
                case APPROVE -> c[1]++;
                case REJECT -> c[2]++;
                case REVIEW -> c[3]++;
            }
        }

        Optional<Map.Entry<String, int[]>> reference = counts.entrySet().stream()
                .filter(e -> e.getValue()[0] >= minGroupSize && !NOT_PROVIDED.equals(e.getKey()))
                .max(Comparator.comparingDouble(e -> rate(e.getValue()[1], e.getValue()[0])));

        double referenceRate = reference.map(e -> rate(e.getValue()[1], e.getValue()[0])).orElse(0.0);

        List<FairnessReport.GroupStats> groups = new ArrayList<>();
        List<String> findings = new ArrayList<>();
        double maxRate = -1;
        double minRate = 2;
        int scoredGroups = 0;

        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            int[] c = e.getValue();
            boolean sufficient = c[0] >= minGroupSize;
            double approvalRate = rate(c[1], c[0]);
            Double air = null;
            boolean flagged = false;
            if (sufficient && reference.isPresent() && referenceRate > 0) {
                air = approvalRate / referenceRate;
                flagged = air < FOUR_FIFTHS_THRESHOLD;
            }
            if (sufficient && !NOT_PROVIDED.equals(e.getKey())) {
                scoredGroups++;
                maxRate = Math.max(maxRate, approvalRate);
                minRate = Math.min(minRate, approvalRate);
            }
            if (flagged) {
                findings.add(String.format(
                        "%s=%s approval rate %.1f%% is %.0f%% of the reference group's (%s) rate, below the four-fifths threshold.",
                        attribute, e.getKey(), approvalRate * 100, air * 100, reference.get().getKey()));
            }
            if (!sufficient) {
                findings.add(String.format("%s=%s has only %d decisions (< %d); not scored.",
                        attribute, e.getKey(), c[0], minGroupSize));
            }
            groups.add(new FairnessReport.GroupStats(e.getKey(), c[0], c[1], c[2], c[3],
                    approvalRate, rate(c[3], c[0]), air, flagged, sufficient));
        }

        FairnessReport.Status status;
        if (scoredGroups < 2) {
            status = FairnessReport.Status.INSUFFICIENT_DATA;
            findings.add(0, "Need at least two groups with " + minGroupSize + "+ decisions to compare outcomes.");
        } else if (groups.stream().anyMatch(FairnessReport.GroupStats::flagged)) {
            status = FairnessReport.Status.DISPARITY_DETECTED;
        } else {
            status = FairnessReport.Status.PASS;
        }

        Double parityGap = scoredGroups >= 2 ? maxRate - minRate : null;

        return new FairnessReport(attribute, observations.size(), minGroupSize,
                reference.map(Map.Entry::getKey).orElse(null), parityGap, status, groups, findings);
    }

    private static double rate(int part, int total) {
        return total == 0 ? 0.0 : part / (double) total;
    }
}
