"""Model bundle shared by training and serving.

Keeping feature preparation in one place (``prepare``) means the FastAPI service can't drift from the
way the model was trained.
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import joblib
import numpy as np
import pandas as pd

from fairloan.features import CATEGORICAL_FEATURES, LOAN_PURPOSES, LOAN_TYPES, MODEL_FEATURES

CATEGORIES: dict[str, list[str]] = {
    "loan_type": list(LOAN_TYPES.values()),
    "loan_purpose": list(LOAN_PURPOSES.values()),
}


def prepare(frame: pd.DataFrame) -> pd.DataFrame:
    """Return exactly ``MODEL_FEATURES`` in order, with derived features and fixed category sets.

    Accepts frames with or without ``loan_to_income``; any extra column (including protected or
    proxy attributes) is dropped here, so it can never reach the model.
    """
    x = frame.copy()
    x["loan_to_income"] = x["loan_amount"] / x["income"]
    for col in CATEGORICAL_FEATURES:
        x[col] = pd.Categorical(x[col].astype("object"), categories=CATEGORIES[col])
    numeric = [c for c in MODEL_FEATURES if c not in CATEGORICAL_FEATURES]
    x[numeric] = x[numeric].astype(float)
    return x[MODEL_FEATURES]


@dataclass
class ModelBundle:
    model: Any
    version: str
    threshold: float = 0.5
    metadata: dict[str, Any] = field(default_factory=dict)

    def predict_proba(self, frame: pd.DataFrame) -> np.ndarray:
        return self.model.predict_proba(prepare(frame))[:, 1]

    def save(self, directory: Path) -> Path:
        directory.mkdir(parents=True, exist_ok=True)
        joblib.dump(self, directory / "model.joblib")
        (directory / "metadata.json").write_text(json.dumps(self.metadata, indent=2, default=str))
        return directory / "model.joblib"

    @staticmethod
    def load(path: Path) -> ModelBundle:
        bundle = joblib.load(path)
        if not isinstance(bundle, ModelBundle):
            raise TypeError(f"{path} does not contain a ModelBundle")
        return bundle
