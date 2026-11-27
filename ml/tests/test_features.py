import numpy as np
import pandas as pd
import pandera.errors
import pytest

from fairloan import features
from fairloan.schema import FEATURE_TABLE


@pytest.mark.parametrize(
    ("code", "expected"),
    [("<20%", 15.0), ("30%-<36%", 33.0), ("42", 42.0), (">60%", 65.0)],
)
def test_parse_dti_maps_buckets_and_exact_values(code: str, expected: float) -> None:
    assert features.parse_dti(code) == expected


@pytest.mark.parametrize("code", ["NA", "Exempt", ""])
def test_parse_dti_unknown_codes_are_missing(code: str) -> None:
    assert np.isnan(features.parse_dti(code))


def test_hispanic_ethnicity_takes_precedence_over_race() -> None:
    assert features.race_ethnicity("White", "Hispanic or Latino") == "HISPANIC_OR_LATINO"
    assert features.race_ethnicity("Black or African American", "Not Hispanic or Latino") == (
        "BLACK_OR_AFRICAN_AMERICAN"
    )
    assert features.race_ethnicity("Race Not Available", "Ethnicity Not Available") == "NOT_PROVIDED"


def test_build_keeps_only_comparable_decisions(raw: pd.DataFrame) -> None:
    mixed = raw.head(10).copy()
    mixed.loc[0, "occupancy_type"] = "2"  # second home
    mixed.loc[1, "lien_status"] = "2"  # subordinate lien
    mixed.loc[2, "action_taken"] = "4"  # withdrawn: not a credit decision
    mixed.loc[3, "income"] = "NA"
    mixed.loc[4, "loan_purpose"] = "4"  # other purpose
    assert len(features.build(mixed)) == 5


def test_income_is_converted_from_thousands(raw: pd.DataFrame) -> None:
    out = features.build(raw.head(1))
    assert out.loc[0, "income"] == float(raw.loc[0, "income"]) * 1000


def test_age_not_available_codes_are_not_age_bands(raw: pd.DataFrame) -> None:
    rows = raw.head(4).copy()
    rows["applicant_age"] = ["8888", "25-34", ">74", "9999"]
    assert list(features.build(rows)["age_band"]) == ["NOT_PROVIDED", "25-34", ">74", "NOT_PROVIDED"]


def test_column_groups_are_disjoint() -> None:
    model = set(features.MODEL_FEATURES)
    assert not model & set(features.AUDIT_COLUMNS)
    assert not model & set(features.PROXY_COLUMNS)


def test_built_table_satisfies_contract(table: pd.DataFrame) -> None:
    FEATURE_TABLE.validate(table)


def test_contract_rejects_unknown_loan_type(table: pd.DataFrame) -> None:
    bad = table.copy()
    bad["loan_type"] = bad["loan_type"].cat.add_categories("CRYPTO")
    bad.loc[0, "loan_type"] = "CRYPTO"
    with pytest.raises(pandera.errors.SchemaError):
        FEATURE_TABLE.validate(bad)
