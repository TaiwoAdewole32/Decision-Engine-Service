"""API contract. Field names are camelCase on the wire to match the Java decision-api."""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

LoanType = Literal["CONVENTIONAL", "FHA", "VA", "USDA_RHS"]
LoanPurpose = Literal["HOME_PURCHASE", "REFINANCE", "CASH_OUT_REFINANCE"]


class _Camel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class ScoreRequest(_Camel):
    """Financial facts only.

    ``extra="forbid"`` is a deliberate firewall: a request that includes race, sex, age or any other
    unknown field is rejected with 422 instead of being silently ignored, so a misbehaving caller is
    caught rather than trusted.
    """

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, extra="forbid")

    loan_amount: float = Field(gt=0, description="Requested amount in dollars")
    income: float = Field(gt=0, description="Annual income in dollars")
    debt_to_income_ratio: float | None = Field(None, ge=0, le=1, description="Fraction, e.g. 0.36")
    loan_to_value_ratio: float | None = Field(None, ge=0, le=2, description="Fraction, e.g. 0.80")
    property_value: float | None = Field(None, gt=0)
    loan_term_months: int | None = Field(None, ge=1, le=600)
    loan_type: LoanType | None = None
    loan_purpose: LoanPurpose | None = None


class ScoreResponse(_Camel):
    model_version: str
    approval_probability: float
    threshold: float


class Health(_Camel):
    status: Literal["UP"]
    model_version: str
