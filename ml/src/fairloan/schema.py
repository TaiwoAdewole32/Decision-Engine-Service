"""Data contract for the modeling table. Training fails fast if upstream data drifts out of shape."""

from __future__ import annotations

import pandera.pandas as pa

from fairloan.features import LOAN_PURPOSES, LOAN_TYPES, RACE_ETHNICITY_GROUPS, SEX_GROUPS

FEATURE_TABLE = pa.DataFrameSchema(
    {
        "loan_amount": pa.Column(float, pa.Check.gt(0)),
        "income": pa.Column(float, pa.Check.gt(0)),
        "loan_to_income": pa.Column(float, pa.Check.gt(0)),
        "debt_to_income_pct": pa.Column(float, pa.Check.in_range(0, 100), nullable=True),
        "loan_to_value_pct": pa.Column(float, pa.Check.in_range(0, 200), nullable=True),
        "property_value": pa.Column(float, pa.Check.gt(0), nullable=True),
        "loan_term_months": pa.Column(float, pa.Check.in_range(1, 600), nullable=True),
        "loan_type": pa.Column("category", pa.Check.isin(list(LOAN_TYPES.values()))),
        "loan_purpose": pa.Column("category", pa.Check.isin(list(LOAN_PURPOSES.values()))),
        "approved": pa.Column(int, pa.Check.isin([0, 1])),
        "race_ethnicity": pa.Column(str, pa.Check.isin(RACE_ETHNICITY_GROUPS)),
        "sex": pa.Column(str, pa.Check.isin(SEX_GROUPS)),
        "age_band": pa.Column(str),
        "tract_minority_pct": pa.Column(float, pa.Check.in_range(0, 100), nullable=True),
        "tract_income_pct_of_msa": pa.Column(float, pa.Check.ge(0), nullable=True),
    },
    strict=True,
    # A dataset where most rows lack DTI is not usable; catch silent upstream format changes.
    checks=pa.Check(lambda df: df["debt_to_income_pct"].notna().mean() >= 0.5, error="DTI mostly missing"),
)
