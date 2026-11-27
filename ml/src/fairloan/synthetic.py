"""Synthetic HMDA-shaped data for tests and offline demos (no download needed).

Approval depends only on DTI and LTV, so a model trained on it has learnable signal but no
dependence on race, sex, age or tract demographics.
"""

from __future__ import annotations

import numpy as np
import pandas as pd

from fairloan.features import parse_dti

_DTI_CODES = ["<20%", "20%-<30%", "30%-<36%", "38", "42", "47", "50%-60%", ">60%", "NA"]
_RACES = ["White", "Black or African American", "Asian", "Race Not Available"]


def make_raw(n: int = 2000, seed: int = 0) -> pd.DataFrame:
    """Raw LAR-like rows: all strings, real HMDA codes."""
    rng = np.random.default_rng(seed)
    dti = rng.choice(_DTI_CODES, n)
    ltv = rng.uniform(40, 105, n)
    dti_num = np.array([parse_dti(d) for d in dti])
    risk = np.nan_to_num(dti_num, nan=40) / 60 + ltv / 120 + rng.normal(0, 0.25, n)
    action = np.where(risk < 1.25, "1", "3")
    income_k = rng.integers(25, 300, n)
    return pd.DataFrame({
        "action_taken": action,
        "loan_amount": (rng.integers(10, 120, n) * 5000 + 5000).astype(str),
        "income": income_k.astype(str),
        "debt_to_income_ratio": dti,
        "loan_to_value_ratio": ltv.round(2).astype(str),
        "property_value": (rng.integers(20, 200, n) * 5000 + 5000).astype(str),
        "loan_term": "360",
        "loan_type": rng.choice(["1", "2", "3", "4"], n, p=[0.7, 0.2, 0.08, 0.02]),
        "loan_purpose": rng.choice(["1", "31", "32"], n),
        "lien_status": "1",
        "occupancy_type": "1",
        "derived_race": rng.choice(_RACES, n),
        "derived_ethnicity": rng.choice(["Not Hispanic or Latino", "Hispanic or Latino"], n, p=[0.85, 0.15]),
        "derived_sex": rng.choice(["Male", "Female", "Joint", "Sex Not Available"], n),
        "applicant_age": rng.choice(["25-34", "35-44", "45-54", ">74", "8888"], n),
        "tract_minority_population_percent": rng.uniform(0, 100, n).round(2).astype(str),
        "tract_to_msa_income_percentage": rng.uniform(40, 200, n).round(2).astype(str),
    })
