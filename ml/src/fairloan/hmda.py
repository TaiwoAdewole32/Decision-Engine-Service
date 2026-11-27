"""Download and load CFPB HMDA Loan Application Register (LAR) data.

Source: the FFIEC HMDA Data Browser API (public, no key needed). Only applications that were
approved and originated (action_taken=1) or denied (action_taken=3) are requested, because the
other outcomes (withdrawn, incomplete, purchased loans) are not credit decisions.
"""

from __future__ import annotations

from pathlib import Path

import pandas as pd
import requests

DATA_BROWSER_CSV = "https://ffiec.cfpb.gov/v2/data-browser-api/view/csv"

# Columns we read from the raw LAR file. Everything else is dropped on load to keep memory small.
RAW_COLUMNS = [
    "action_taken",
    "loan_amount",
    "income",
    "debt_to_income_ratio",
    "loan_to_value_ratio",
    "property_value",
    "loan_term",
    "loan_type",
    "loan_purpose",
    "lien_status",
    "occupancy_type",
    "derived_race",
    "derived_ethnicity",
    "derived_sex",
    "applicant_age",
    "tract_minority_population_percent",
    "tract_to_msa_income_percentage",
]


def raw_path(data_dir: Path, state: str, year: int) -> Path:
    return data_dir / "raw" / f"hmda_{state.upper()}_{year}.csv"


def download(state: str, year: int, data_dir: Path, timeout_s: int = 600) -> Path:
    """Stream one state-year of decided applications to ``data/raw``. Skips the download if cached."""
    dest = raw_path(data_dir, state, year)
    if dest.exists() and dest.stat().st_size > 0:
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    params = {"states": state.upper(), "years": str(year), "actions_taken": "1,3"}
    tmp = dest.with_suffix(".part")
    with requests.get(DATA_BROWSER_CSV, params=params, stream=True, timeout=timeout_s) as resp:
        resp.raise_for_status()
        with tmp.open("wb") as fh:
            for chunk in resp.iter_content(chunk_size=1 << 20):
                fh.write(chunk)
    tmp.replace(dest)
    return dest


def load_raw(path: Path) -> pd.DataFrame:
    """Read a LAR CSV as strings. HMDA mixes numbers with codes like 'Exempt' and 'NA', so parsing is
    left to the feature step, which knows what each code means."""
    return pd.read_csv(path, usecols=lambda c: c in RAW_COLUMNS, dtype=str, keep_default_na=False)
