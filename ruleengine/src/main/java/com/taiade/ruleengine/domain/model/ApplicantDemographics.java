package com.taiade.ruleengine.domain.model;

/**
 * Self-reported, optional demographic information, modeled on the categories lenders collect
 * for HMDA reporting.
 *
 * <p>This record is used ONLY by the fairness audit. It is never converted into {@link CaseData}
 * and is never visible to rules. Collecting it (voluntarily) is what makes it possible to measure
 * whether a "colorblind" rule set still produces unequal outcomes.
 */
public record ApplicantDemographics(RaceEthnicity raceEthnicity, Sex sex) {

    public static ApplicantDemographics notProvided() {
        return new ApplicantDemographics(RaceEthnicity.NOT_PROVIDED, Sex.NOT_PROVIDED);
    }

    public ApplicantDemographics {
        raceEthnicity = raceEthnicity == null ? RaceEthnicity.NOT_PROVIDED : raceEthnicity;
        sex = sex == null ? Sex.NOT_PROVIDED : sex;
    }

    public enum RaceEthnicity {
        AMERICAN_INDIAN_OR_ALASKA_NATIVE,
        ASIAN,
        BLACK_OR_AFRICAN_AMERICAN,
        HISPANIC_OR_LATINO,
        NATIVE_HAWAIIAN_OR_OTHER_PACIFIC_ISLANDER,
        WHITE,
        TWO_OR_MORE,
        NOT_PROVIDED
    }

    public enum Sex {
        FEMALE,
        MALE,
        NOT_PROVIDED
    }
}
