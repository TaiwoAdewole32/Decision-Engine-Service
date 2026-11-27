"""Python counterpart of the Java ProtectedAttributeFirewallTest.

Metamorphic property: for any applicant, changing race/ethnicity, sex, age or census-tract
demographics must never change the model's score.
"""

import pandas as pd
from hypothesis import HealthCheck, given, settings
from hypothesis import strategies as st

from fairloan import features
from fairloan.scoring import ModelBundle, prepare

PROTECTED_VALUES = {
    "race_ethnicity": st.sampled_from(features.RACE_ETHNICITY_GROUPS),
    "sex": st.sampled_from(features.SEX_GROUPS),
    "age_band": st.sampled_from(["<25", "25-34", "55-64", ">74", "NOT_PROVIDED"]),
    "tract_minority_pct": st.floats(0, 100),
    "tract_income_pct_of_msa": st.floats(0, 300),
}


def test_no_protected_or_proxy_column_is_a_model_feature() -> None:
    forbidden = set(features.AUDIT_COLUMNS) | set(features.PROXY_COLUMNS)
    assert not forbidden & set(features.MODEL_FEATURES)


def test_prepare_drops_everything_but_model_features(table: pd.DataFrame) -> None:
    assert list(prepare(table).columns) == features.MODEL_FEATURES


@settings(max_examples=60, deadline=None, suppress_health_check=[HealthCheck.function_scoped_fixture])
@given(row_index=st.integers(0, 499), changes=st.fixed_dictionaries(PROTECTED_VALUES))
def test_changing_protected_attributes_never_changes_score(
    bundle: ModelBundle, table: pd.DataFrame, row_index: int, changes: dict[str, object]
) -> None:
    original = table.iloc[[row_index]]
    altered = original.copy()
    for col, value in changes.items():
        altered[col] = value
    assert bundle.predict_proba(altered)[0] == bundle.predict_proba(original)[0]
