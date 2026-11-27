"""Train the baseline approval model and report accuracy plus per-group outcomes.

Sprint 1 scope: a single LightGBM baseline and a simple four-fifths report that mirrors the Java
``FairnessAuditor``. Fairlearn metrics and mitigation models arrive in Sprint 2.
"""

from __future__ import annotations

import hashlib
from dataclasses import dataclass
from typing import Any

import numpy as np
import pandas as pd
from lightgbm import LGBMClassifier
from sklearn.metrics import accuracy_score, brier_score_loss, roc_auc_score
from sklearn.model_selection import train_test_split

from fairloan.features import TARGET
from fairloan.schema import FEATURE_TABLE
from fairloan.scoring import ModelBundle, prepare

FOUR_FIFTHS = 0.80
NOT_PROVIDED = "NOT_PROVIDED"


@dataclass(frozen=True)
class TrainConfig:
    test_size: float = 0.2
    seed: int = 42
    threshold: float = 0.5
    min_group_size: int = 30
    n_estimators: int = 300
    learning_rate: float = 0.05
    num_leaves: int = 31


def group_report(groups: pd.Series, approved: np.ndarray, min_group_size: int) -> dict[str, Any]:
    """Approval rate and adverse impact ratio per group.

    Same rules as the Java FairnessAuditor: groups under ``min_group_size`` are reported but not scored,
    and NOT_PROVIDED is never the reference group.
    """
    frame = pd.DataFrame({"group": groups.to_numpy(), "approved": approved})
    stats = frame.groupby("group")["approved"].agg(["count", "mean"]).rename(columns={"mean": "rate"})
    eligible = stats[(stats["count"] >= min_group_size) & (stats.index != NOT_PROVIDED)]
    reference = eligible["rate"].idxmax() if len(eligible) else None
    ref_rate = float(eligible["rate"].max()) if len(eligible) else 0.0

    rows = []
    for group, row in stats.sort_values("count", ascending=False).iterrows():
        sufficient = row["count"] >= min_group_size
        air = float(row["rate"] / ref_rate) if sufficient and ref_rate > 0 else None
        rows.append({
            "group": group,
            "count": int(row["count"]),
            "approval_rate": round(float(row["rate"]), 4),
            "adverse_impact_ratio": None if air is None else round(air, 4),
            "flagged": air is not None and air < FOUR_FIFTHS,
            "sufficient_sample": bool(sufficient),
        })
    return {"reference_group": reference, "groups": rows}


def data_fingerprint(table: pd.DataFrame) -> str:
    hashed = pd.util.hash_pandas_object(table, index=False).to_numpy()
    return hashlib.sha256(hashed.tobytes()).hexdigest()[:12]


def train(table: pd.DataFrame, dataset_name: str, config: TrainConfig = TrainConfig()) -> ModelBundle:
    FEATURE_TABLE.validate(table)

    train_df, test_df = train_test_split(
        table, test_size=config.test_size, random_state=config.seed, stratify=table[TARGET]
    )
    model = LGBMClassifier(
        n_estimators=config.n_estimators,
        learning_rate=config.learning_rate,
        num_leaves=config.num_leaves,
        random_state=config.seed,
        verbose=-1,
    )
    model.fit(prepare(train_df), train_df[TARGET])

    proba = model.predict_proba(prepare(test_df))[:, 1]
    predicted = (proba >= config.threshold).astype(int)
    y_test = test_df[TARGET].to_numpy()

    fingerprint = data_fingerprint(table)
    version = f"{dataset_name}-lgbm-{fingerprint}"
    metadata: dict[str, Any] = {
        "model_version": version,
        "dataset": dataset_name,
        "data_fingerprint": fingerprint,
        "rows": {"train": len(train_df), "test": len(test_df)},
        "config": config.__dict__,
        "metrics": {
            "auc": round(float(roc_auc_score(y_test, proba)), 4),
            "accuracy": round(float(accuracy_score(y_test, predicted)), 4),
            "brier": round(float(brier_score_loss(y_test, proba)), 4),
            "base_approval_rate": round(float(y_test.mean()), 4),
            "predicted_approval_rate": round(float(predicted.mean()), 4),
        },
        # Historical labels are themselves the product of past (possibly biased) lending, so report
        # both what lenders did and what the model would do.
        "fairness": {
            attr: {
                "historical": group_report(test_df[attr], y_test, config.min_group_size),
                "model": group_report(test_df[attr], predicted, config.min_group_size),
            }
            for attr in ("race_ethnicity", "sex")
        },
    }
    return ModelBundle(model=model, version=version, threshold=config.threshold, metadata=metadata)


def log_to_mlflow(bundle: ModelBundle, tracking_uri: str, experiment: str = "fairloan") -> str:
    import mlflow  # optional dependency: pip install -e ".[tracking]"

    mlflow.set_tracking_uri(tracking_uri)
    mlflow.set_experiment(experiment)
    with mlflow.start_run(run_name=bundle.version) as run:
        mlflow.log_params({k: v for k, v in bundle.metadata["config"].items()})
        mlflow.log_param("dataset", bundle.metadata["dataset"])
        mlflow.log_metrics(bundle.metadata["metrics"])
        for attr, reports in bundle.metadata["fairness"].items():
            for g in reports["model"]["groups"]:
                if g["adverse_impact_ratio"] is not None:
                    mlflow.log_metric(f"air.{attr}.{g['group']}", g["adverse_impact_ratio"])
        mlflow.log_dict(bundle.metadata, "metadata.json")
        return str(run.info.run_id)
