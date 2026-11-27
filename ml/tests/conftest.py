"""Synthetic HMDA-shaped fixtures, so tests never need the real download."""

from __future__ import annotations

import pandas as pd
import pytest

from fairloan import features
from fairloan.scoring import ModelBundle
from fairloan.synthetic import make_raw
from fairloan.train import TrainConfig, train


@pytest.fixture(scope="session")
def raw() -> pd.DataFrame:
    return make_raw()


@pytest.fixture(scope="session")
def table(raw: pd.DataFrame) -> pd.DataFrame:
    return features.build(raw)


@pytest.fixture(scope="session")
def bundle(table: pd.DataFrame) -> ModelBundle:
    return train(table, "synthetic", TrainConfig(n_estimators=50))
