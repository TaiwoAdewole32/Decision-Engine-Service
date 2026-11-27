"""Turn raw HMDA LAR rows into a modeling table.

Three disjoint column groups come out of :func:`build`:

* ``MODEL_FEATURES``: the only columns a model may train or score on. No protected attribute and no
  known geographic proxy is in this list. ``tests/test_firewall.py`` enforces that.
* ``AUDIT_COLUMNS``: race/ethnicity, sex and age. Used to *measure* and *mitigate* bias, never as model
  inputs.
* ``PROXY_COLUMNS``: census-tract demographics. Kept for proxy-leakage analysis (Sprint 2), excluded
  from the model because they encode neighbourhood racial composition (the modern form of redlining).

Group labels use the same names as the Java ``ApplicantDemographics`` enums so offline (Python) and
online (Java) fairness reports can be compared directly.
"""

from __future__ import annotations

import numpy as np
import pandas as pd

TARGET = "approved"

MODEL_FEATURES = [
    "loan_amount",
    "income",
    "loan_to_income",
    "debt_to_income_pct",
    "loan_to_value_pct",
    "property_value",
    "loan_term_months",
    "loan_type",
    "loan_purpose",
]
CATEGORICAL_FEATURES = ["loan_type", "loan_purpose"]

AUDIT_COLUMNS = ["race_ethnicity", "sex", "age_band"]
PROXY_COLUMNS = ["tract_minority_pct", "tract_income_pct_of_msa"]

# HMDA codes -> names shared with the Java service.
LOAN_TYPES = {"1": "CONVENTIONAL", "2": "FHA", "3": "VA", "4": "USDA_RHS"}
LOAN_PURPOSES = {"1": "HOME_PURCHASE", "31": "REFINANCE", "32": "CASH_OUT_REFINANCE"}

_RACE = {
    "White": "WHITE",
    "Black or African American": "BLACK_OR_AFRICAN_AMERICAN",
    "Asian": "ASIAN",
    "American Indian or Alaska Native": "AMERICAN_INDIAN_OR_ALASKA_NATIVE",
    "Native Hawaiian or Other Pacific Islander": "NATIVE_HAWAIIAN_OR_OTHER_PACIFIC_ISLANDER",
    "2 or more minority races": "TWO_OR_MORE",
    # Co-applicants reporting different races. The Java enum has no JOINT value, so it is grouped with
    # TWO_OR_MORE; revisit if joint applications need their own audit group.
    "Joint": "TWO_OR_MORE",
}
_SEX = {"Male": "MALE", "Female": "FEMALE"}

RACE_ETHNICITY_GROUPS = sorted({*_RACE.values(), "HISPANIC_OR_LATINO", "NOT_PROVIDED"})
SEX_GROUPS = ["FEMALE", "MALE", "NOT_PROVIDED"]

# HMDA reports DTI as buckets below 36% and above 50%, and as exact integers from 36 to 49.
# Buckets map to their midpoint so the column stays numeric and ordered.
_DTI_BUCKETS = {"<20%": 15.0, "20%-<30%": 25.0, "30%-<36%": 33.0, "50%-60%": 55.0, ">60%": 65.0}


def parse_dti(value: str) -> float:
    if value in _DTI_BUCKETS:
        return _DTI_BUCKETS[value]
    try:
        return float(value)
    except ValueError:  # "NA", "Exempt", ""
        return np.nan


def _numeric(series: pd.Series) -> pd.Series:
    # Always float: to_numeric would return int64 when every value happens to be whole, making the
    # column type depend on the data.
    return pd.to_numeric(series, errors="coerce").astype(float)


def race_ethnicity(derived_race: str, derived_ethnicity: str) -> str:
    """HMDA-style combined category: Hispanic or Latino ethnicity takes precedence over race."""
    if derived_ethnicity == "Hispanic or Latino":
        return "HISPANIC_OR_LATINO"
    return _RACE.get(derived_race, "NOT_PROVIDED")


def build(raw: pd.DataFrame) -> pd.DataFrame:
    """Filter to comparable decisions and engineer features. Returns features + target + audit + proxy."""
    df = raw[
        raw["action_taken"].isin(["1", "3"])
        # Owner-occupied, first-lien home purchase and refinance loans only: the most comparable
        # population, and the one fair-lending exams focus on.
        & (raw["occupancy_type"] == "1")
        & (raw["lien_status"] == "1")
        & raw["loan_purpose"].isin(list(LOAN_PURPOSES))
        & raw["loan_type"].isin(list(LOAN_TYPES))
    ].copy()

    out = pd.DataFrame(index=df.index)
    out["loan_amount"] = _numeric(df["loan_amount"])
    out["income"] = _numeric(df["income"]) * 1000.0  # HMDA reports income in $ thousands
    out["debt_to_income_pct"] = df["debt_to_income_ratio"].map(parse_dti).astype(float)
    out["loan_to_value_pct"] = _numeric(df["loan_to_value_ratio"]).clip(upper=200)
    out["property_value"] = _numeric(df["property_value"])
    out["loan_term_months"] = _numeric(df["loan_term"])
    out["loan_type"] = df["loan_type"].map(LOAN_TYPES)
    out["loan_purpose"] = df["loan_purpose"].map(LOAN_PURPOSES)

    # Income and amount are required; rows without positive income can't be underwritten.
    out = out[(out["income"] > 0) & (out["loan_amount"] > 0)]
    out["loan_to_income"] = out["loan_amount"] / out["income"]
    out[TARGET] = (df.loc[out.index, "action_taken"] == "1").astype(int)

    src = df.loc[out.index]
    out["race_ethnicity"] = [
        race_ethnicity(r, e) for r, e in zip(src["derived_race"], src["derived_ethnicity"], strict=True)
    ]
    out["sex"] = src["derived_sex"].map(_SEX).fillna("NOT_PROVIDED")
    # HMDA age bands are "<25", "25-34" ... "65-74", ">74"; "8888"/"9999" mean not available.
    valid_age = src["applicant_age"].str.fullmatch(r"<25|\d{2}-\d{2}|>74")
    out["age_band"] = src["applicant_age"].where(valid_age, "NOT_PROVIDED")
    out["tract_minority_pct"] = _numeric(src["tract_minority_population_percent"])
    out["tract_income_pct_of_msa"] = _numeric(src["tract_to_msa_income_percentage"])

    for col in CATEGORICAL_FEATURES:
        out[col] = out[col].astype("category")
    return out.reset_index(drop=True)[[*MODEL_FEATURES, TARGET, *AUDIT_COLUMNS, *PROXY_COLUMNS]]
