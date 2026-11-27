# fairloan: ML pipeline

Trains the approval model on public CFPB HMDA data and reports outcomes per race/ethnicity and sex
group. The scoring service in `services/ml-service` uses this package for feature preparation, so
training and serving can't drift apart.

## Quick start

```bash
cd ml
python -m venv .venv && .venv/Scripts/activate      # macOS/Linux: source .venv/bin/activate
pip install -e ".[dev]"                             # add ,tracking for MLflow
python -m fairloan.cli train                        # downloads Delaware 2023 (~11 MB) on first run
python -m fairloan.cli train --state GA --year 2023 # a larger state
python -m fairloan.cli train --mlflow-uri sqlite:///mlflow.db
pytest
```

The model is written to `ml/artifacts/baseline/` (`model.joblib` + `metadata.json`, git-ignored).

## Column groups

| Group | Columns | Used for |
|---|---|---|
| `MODEL_FEATURES` | loan amount, income, loan-to-income, DTI, LTV, property value, term, loan type, purpose | Training and scoring |
| `AUDIT_COLUMNS` | race/ethnicity, sex, age band | Measuring and (Sprint 2) mitigating bias. Never model inputs |
| `PROXY_COLUMNS` | tract minority %, tract income % of MSA | Proxy-leakage analysis only. Excluded because they encode neighbourhood racial composition |

`tests/test_firewall.py` checks, with Hypothesis, that changing any audit or proxy column never
changes a score.

## Population

Owner-occupied, first-lien home purchase and refinance applications that were either originated
(`action_taken=1`) or denied (`action_taken=3`). HMDA has no credit score, so the model only sees
what the public data records. Treat its results as a fairness study, not an underwriting model.
