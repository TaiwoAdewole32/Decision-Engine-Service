package com.taiade.ruleengine.fairness;

import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.fairness.FairnessAuditor.Observation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FairnessAuditorTest {

    private final FairnessAuditor auditor = new FairnessAuditor(10);

    private static void add(List<Observation> list, String group, int approved, int rejected, int review) {
        for (int i = 0; i < approved; i++) list.add(new Observation(group, Decision.APPROVE));
        for (int i = 0; i < rejected; i++) list.add(new Observation(group, Decision.REJECT));
        for (int i = 0; i < review; i++) list.add(new Observation(group, Decision.REVIEW));
    }

    private static FairnessReport.GroupStats group(FairnessReport r, String name) {
        return r.groups().stream().filter(g -> g.group().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void equalOutcomesPass() {
        List<Observation> obs = new ArrayList<>();
        add(obs, "WHITE", 60, 40, 0);
        add(obs, "BLACK_OR_AFRICAN_AMERICAN", 58, 42, 0);
        FairnessReport r = auditor.audit("RACE_ETHNICITY", obs);
        assertEquals(FairnessReport.Status.PASS, r.status());
        assertEquals("WHITE", r.referenceGroup());
        assertEquals(0.02, r.demographicParityGap(), 1e-9);
    }

    @Test
    void fourFifthsRuleViolationIsFlagged() {
        List<Observation> obs = new ArrayList<>();
        add(obs, "WHITE", 70, 30, 0);                    // 70%
        add(obs, "BLACK_OR_AFRICAN_AMERICAN", 45, 50, 5); // 45% -> AIR 0.64
        add(obs, "ASIAN", 65, 35, 0);                    // 65% -> AIR 0.93
        FairnessReport r = auditor.audit("RACE_ETHNICITY", obs);

        assertEquals(FairnessReport.Status.DISPARITY_DETECTED, r.status());
        FairnessReport.GroupStats black = group(r, "BLACK_OR_AFRICAN_AMERICAN");
        assertTrue(black.flagged());
        assertEquals(0.45 / 0.70, black.adverseImpactRatio(), 1e-9);
        assertEquals(0.05, black.reviewRate(), 1e-9);
        assertFalse(group(r, "ASIAN").flagged());
        assertTrue(r.findings().stream().anyMatch(f -> f.contains("four-fifths")));
    }

    @Test
    void smallGroupsAreReportedButNotScored() {
        List<Observation> obs = new ArrayList<>();
        add(obs, "WHITE", 70, 30, 0);
        add(obs, "NATIVE_HAWAIIAN_OR_OTHER_PACIFIC_ISLANDER", 1, 4, 0);
        FairnessReport r = auditor.audit("RACE_ETHNICITY", obs);
        FairnessReport.GroupStats small = group(r, "NATIVE_HAWAIIAN_OR_OTHER_PACIFIC_ISLANDER");
        assertFalse(small.sufficientData());
        assertFalse(small.flagged());
        assertNull(small.adverseImpactRatio());
        assertEquals(FairnessReport.Status.INSUFFICIENT_DATA, r.status());
    }

    @Test
    void notProvidedIsNeverTheReferenceGroup() {
        List<Observation> obs = new ArrayList<>();
        add(obs, FairnessAuditor.NOT_PROVIDED, 95, 5, 0);
        add(obs, "WHITE", 60, 40, 0);
        add(obs, "HISPANIC_OR_LATINO", 55, 45, 0);
        FairnessReport r = auditor.audit("RACE_ETHNICITY", obs);
        assertEquals("WHITE", r.referenceGroup());
    }

    @Test
    void emptyInputIsInsufficient() {
        FairnessReport r = auditor.audit("SEX", List.of());
        assertEquals(FairnessReport.Status.INSUFFICIENT_DATA, r.status());
        assertNull(r.demographicParityGap());
    }
}
