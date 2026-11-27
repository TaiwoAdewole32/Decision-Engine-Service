package com.taiade.ruleengine.fairness;

import com.taiade.ruleengine.api.LoanApplicationRequest;
import com.taiade.ruleengine.domain.condition.ComparisonCondition;
import com.taiade.ruleengine.domain.condition.ComparisonCondition.Field;
import com.taiade.ruleengine.domain.condition.Operator;
import com.taiade.ruleengine.domain.model.ApplicantDemographics;
import com.taiade.ruleengine.domain.model.ApplicantDemographics.RaceEthnicity;
import com.taiade.ruleengine.domain.model.ApplicantDemographics.Sex;
import com.taiade.ruleengine.domain.model.DecisionResult;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
import com.taiade.ruleengine.domain.rule.DefaultLendingRules;
import com.taiade.ruleengine.domain.rule.Rule;
import com.taiade.ruleengine.domain.rule.RuleEngine;
import com.taiade.ruleengine.domain.rule.action.AddScoreAction;
import com.taiade.ruleengine.scoring.MlScoreRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** Guarantees that protected characteristics cannot influence a decision. */
class ProtectedAttributeFirewallTest {

    private static final List<String> FORBIDDEN =
            List.of("RACE", "ETHNICITY", "SEX", "GENDER", "AGE", "TRACT", "ZIP", "DEMOGRAPHIC");

    private static LoanApplicationRequest request(ApplicantDemographics demographics) {
        return new LoanApplicationRequest("x", 40, 85_000, 680, 0.38, false, 270_000, 300_000, 360,
                LoanPurpose.HOME_PURCHASE, LoanType.FHA, EmploymentStatus.EMPLOYED, demographics);
    }

    @Test
    void identicalFinancialsGetIdenticalDecisionsRegardlessOfDemographics() {
        RuleEngine engine = DefaultLendingRules.engine();
        DecisionResult baseline = engine.evaluate(request(ApplicantDemographics.notProvided()).toCaseData()
                .withModelApprovalProbability(0.8));
        for (RaceEthnicity race : RaceEthnicity.values()) {
            for (Sex sex : Sex.values()) {
                DecisionResult r = engine.evaluate(request(new ApplicantDemographics(race, sex)).toCaseData()
                        .withModelApprovalProbability(0.8));
                assertEquals(baseline, r, "decision changed for " + race + "/" + sex);
            }
        }
    }

    @Test
    void identicalFinancialsSendIdenticalRequestsToTheModel() {
        MlScoreRequest baseline = MlScoreRequest.from(request(ApplicantDemographics.notProvided()).toCaseData());
        for (RaceEthnicity race : RaceEthnicity.values()) {
            for (Sex sex : Sex.values()) {
                assertEquals(baseline, MlScoreRequest.from(request(new ApplicantDemographics(race, sex)).toCaseData()));
            }
        }
    }

    @Test
    void rulesHaveNoWayToReadProtectedCharacteristics() {
        List<String> fields = Arrays.stream(Field.values()).map(Enum::name).toList();
        for (String forbidden : List.of("RACE", "ETHNICITY", "SEX", "GENDER", "RACE_ETHNICITY")) {
            assertFalse(fields.stream().anyMatch(f -> f.contains(forbidden)), forbidden + " must not be a rule field");
        }
    }

    @Test
    void modelRequestHasNoProtectedOrLocationFields() {
        for (RecordComponent c : MlScoreRequest.class.getRecordComponents()) {
            String name = c.getName().toUpperCase(Locale.ROOT);
            for (String forbidden : FORBIDDEN) {
                assertFalse(name.contains(forbidden), "MlScoreRequest." + c.getName() + " looks protected or a proxy");
            }
        }
    }

    @Test
    void defaultRuleSetHasNoFairnessWarnings() {
        assertTrue(RuleSetLinter.lint(DefaultLendingRules.rules()).isEmpty());
    }

    @Test
    void linterFlagsRulesThatUseAge() {
        Rule ageRule = new Rule("AGE_BONUS", new ComparisonCondition(Field.AGE, Operator.LESS_THAN, 40),
                List.of(new AddScoreAction(10)), 50, false);
        List<String> warnings = RuleSetLinter.lint(List.of(ageRule));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("AGE_BONUS"));
    }
}
