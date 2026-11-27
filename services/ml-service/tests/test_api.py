import json
from collections.abc import Iterator
from pathlib import Path

import pytest
from fairloan import features
from fairloan.synthetic import make_raw
from fairloan.train import TrainConfig, train
from fastapi.testclient import TestClient

from app.main import create_app

REPO_ROOT = Path(__file__).resolve().parents[3]

APPLICANT = {
    "loanAmount": 250_000,
    "income": 95_000,
    "debtToIncomeRatio": 0.32,
    "loanToValueRatio": 0.80,
    "propertyValue": 312_500,
    "loanTermMonths": 360,
    "loanType": "CONVENTIONAL",
    "loanPurpose": "HOME_PURCHASE",
}


@pytest.fixture(scope="module")
def client() -> Iterator[TestClient]:
    bundle = train(features.build(make_raw(1500)), "synthetic", TrainConfig(n_estimators=40))
    with TestClient(create_app(bundle)) as c:  # context manager runs the lifespan
        yield c


def test_health_reports_model_version(client: TestClient) -> None:
    body = client.get("/health").json()
    assert body["status"] == "UP"
    assert body["modelVersion"].startswith("synthetic-lgbm-")


def test_score_returns_probability(client: TestClient) -> None:
    resp = client.post("/v1/score", json=APPLICANT)
    assert resp.status_code == 200
    body = resp.json()
    assert 0.0 <= body["approvalProbability"] <= 1.0
    assert body["threshold"] == 0.5


def test_accepts_shared_contract_example(client: TestClient) -> None:
    """The Java decision-api's HttpApprovalModelTest sends exactly this payload."""
    example = json.loads((REPO_ROOT / "contracts" / "score-request.example.json").read_text())
    assert client.post("/v1/score", json=example).status_code == 200


def test_optional_fields_may_be_missing(client: TestClient) -> None:
    resp = client.post("/v1/score", json={"loanAmount": 150_000, "income": 60_000})
    assert resp.status_code == 200


def test_riskier_application_scores_lower(client: TestClient) -> None:
    safe = client.post("/v1/score", json=APPLICANT).json()["approvalProbability"]
    risky = client.post(
        "/v1/score", json={**APPLICANT, "debtToIncomeRatio": 0.65, "loanToValueRatio": 1.05}
    ).json()["approvalProbability"]
    assert risky < safe


@pytest.mark.parametrize("field", ["race", "raceEthnicity", "sex", "age", "censusTract"])
def test_protected_or_unknown_fields_are_rejected(client: TestClient, field: str) -> None:
    resp = client.post("/v1/score", json={**APPLICANT, field: "anything"})
    assert resp.status_code == 422


@pytest.mark.parametrize(
    "patch",
    [{"income": 0}, {"debtToIncomeRatio": 1.5}, {"loanType": "CRYPTO"}, {"loanAmount": -1}],
)
def test_invalid_values_are_rejected(client: TestClient, patch: dict[str, object]) -> None:
    assert client.post("/v1/score", json={**APPLICANT, **patch}).status_code == 422
