"""FastAPI scoring service.

Run locally:  MODEL_PATH=../../ml/artifacts/baseline/model.joblib uvicorn app.main:app --port 8000
"""

from __future__ import annotations

import os
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from pathlib import Path

import pandas as pd
from fairloan.scoring import ModelBundle
from fastapi import FastAPI, Request

from app.schemas import Health, ScoreRequest, ScoreResponse

DEFAULT_MODEL_PATH = Path(__file__).resolve().parents[3] / "ml" / "artifacts" / "baseline" / "model.joblib"


def _pct(fraction: float | None) -> float | None:
    return None if fraction is None else fraction * 100


def to_feature_frame(req: ScoreRequest) -> pd.DataFrame:
    """Convert API units (fractions) to training units (HMDA percentages)."""
    return pd.DataFrame([{
        "loan_amount": req.loan_amount,
        "income": req.income,
        "debt_to_income_pct": _pct(req.debt_to_income_ratio),
        "loan_to_value_pct": _pct(req.loan_to_value_ratio),
        "property_value": req.property_value,
        "loan_term_months": req.loan_term_months,
        "loan_type": req.loan_type,
        "loan_purpose": req.loan_purpose,
    }])


def create_app(bundle: ModelBundle | None = None) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        app.state.bundle = bundle or ModelBundle.load(Path(os.environ.get("MODEL_PATH", DEFAULT_MODEL_PATH)))
        yield

    app = FastAPI(title="Fair-Loan ML Service", version="0.1.0", lifespan=lifespan)

    @app.get("/health", response_model=Health, response_model_by_alias=True)
    def health(request: Request) -> Health:
        return Health(status="UP", model_version=request.app.state.bundle.version)

    @app.post("/v1/score", response_model=ScoreResponse, response_model_by_alias=True)
    def score(req: ScoreRequest, request: Request) -> ScoreResponse:
        b: ModelBundle = request.app.state.bundle
        proba = round(float(b.predict_proba(to_feature_frame(req))[0]), 6)
        return ScoreResponse(model_version=b.version, approval_probability=proba, threshold=b.threshold)

    return app


app = create_app()
