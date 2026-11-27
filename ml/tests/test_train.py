from pathlib import Path

import numpy as np
import pandas as pd

from fairloan.scoring import ModelBundle
from fairloan.train import group_report


def test_model_learns_signal(bundle: ModelBundle) -> None:
    assert bundle.metadata["metrics"]["auc"] > 0.75


def test_metadata_records_version_and_fairness(bundle: ModelBundle) -> None:
    meta = bundle.metadata
    assert meta["model_version"] == bundle.version
    assert bundle.version.startswith("synthetic-lgbm-")
    for attr in ("race_ethnicity", "sex"):
        assert {"historical", "model"} <= meta["fairness"][attr].keys()


def test_bundle_round_trips(bundle: ModelBundle, table: pd.DataFrame, tmp_path: Path) -> None:
    loaded = ModelBundle.load(bundle.save(tmp_path))
    np.testing.assert_allclose(loaded.predict_proba(table.head(20)), bundle.predict_proba(table.head(20)))
    assert (tmp_path / "metadata.json").exists()


def test_group_report_four_fifths_rule() -> None:
    groups = pd.Series(["A"] * 100 + ["B"] * 100 + ["NOT_PROVIDED"] * 100 + ["TINY"] * 5)
    approved = np.array([1] * 90 + [0] * 10 + [1] * 60 + [0] * 40 + [1] * 100 + [1] * 5)
    report = group_report(groups, approved, min_group_size=30)
    by_group = {g["group"]: g for g in report["groups"]}

    # NOT_PROVIDED has the highest rate but must never be the reference group.
    assert report["reference_group"] == "A"
    assert by_group["B"]["adverse_impact_ratio"] == round(0.60 / 0.90, 4)
    assert by_group["B"]["flagged"] is True
    assert by_group["TINY"]["sufficient_sample"] is False
    assert by_group["TINY"]["adverse_impact_ratio"] is None
