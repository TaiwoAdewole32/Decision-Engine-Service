# Fair-Loan Decision Engine

![CI](https://github.com/TaiwoAdewole32/Decision-Engine-Service/actions/workflows/ci.yml/badge.svg)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![Python 3.12](https://img.shields.io/badge/Python-3.12-blue)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)

An explainable, fairness-audited **mortgage** decision service. Every decision comes with the exact
rules that fired, a rule-by-rule trace, the score from a machine-learning model trained on public
CFPB HMDA data, and specific reasons for a denial. The service also keeps checking whether its
outcomes differ across racial, ethnic and sex groups.

## Why

For decades, Black and Hispanic applicants have been denied mortgages at higher rates than white
applicants with similar finances. Automated lending can repeat that pattern, often in ways nobody
can see. Removing race from the inputs does not solve it on its own: rules and models built on
"neutral" data can still produce unequal results, for example through neighbourhood data that
encodes the racial makeup of an area.

This project takes a three-part approach:

1. **Blind decisions.** Neither the rule engine nor the ML model can see race, ethnicity, sex, age
   or census-tract demographics. Those fields do not exist in their input types. Tests in Java and
   Python prove that changing them never changes a decision or a score.
2. **Explain everything.** Every decision stores its inputs, its rule-set and model versions, the
   rules that matched, and a trace that includes the actual values checked. Rejections carry
   specific adverse-action reasons, as the Equal Credit Opportunity Act (Reg B) requires.
3. **Measure outcomes anyway.** Applicants can optionally self-report demographics using HMDA
   categories. These are stored apart from the decision inputs and used only for auditing:
   approval rates, adverse impact ratios (the **four-fifths rule**), demographic parity gaps, and
   how often each group is sent to manual review.

## Architecture

```mermaid
flowchart LR
    A[POST /api/v1/decisions] --> B{Split request}
    B -- financial facts --> C[CaseData]
    B -- self-reported demographics --> D[(audit columns)]
    C -- 8 financial fields only --> M[ml-service · FastAPI<br/>HMDA-trained LightGBM]
    M -- approval probability --> E
    C --> E[RuleEngine<br/>knock-outs → scoring incl. model → DecisionPolicy]
    E --> F[DecisionResult<br/>decision · score · reasons · trace]
    F --> G[(PostgreSQL<br/>Flyway-managed)]
    D --> G
    G --> H[FairnessAuditor<br/>AIR · four-fifths · parity gap]
    H --> I[GET /api/v1/fairness/report]
    T[ml/ training pipeline<br/>HMDA → contract → features → model] -. model artifact .-> M
    T -. runs .-> L[(MLflow)]
```

If the ML service is slow, down, or rejects a request, the decision is **routed to a human
underwriter (REVIEW)**. It is never made automatically on partial information. A circuit breaker
stops a dead service from slowing every request.

| Component | What it does |
|---|---|
| `ruleengine/` (Java 21, Spring Boot 4) | System of record and decision API |
| ↳ `domain.condition` / `domain.rule` | Composable `AND`/`OR`/`NOT`/comparison conditions that explain themselves; the priority-ordered, versioned rule set `mortgage-v1` |
| ↳ `domain.scoring` / `scoring` | `ApprovalModel` port and its HTTP client (RestClient + Resilience4j circuit breaker) |
| ↳ `fairness` | `FairnessAuditor` (disparate-impact metrics on live decisions) and `RuleSetLinter` (flags ECOA-sensitive fields such as age) |
| ↳ `api` / `service` / `persistence` | REST controllers, RFC 9457 problem responses, JPA entities, Flyway migrations |
| `ml/` (Python) | HMDA download, Pandera data contract, features, LightGBM training, per-group fairness report. See [ml/README.md](ml/README.md) |
| `services/ml-service/` (FastAPI) | `/v1/score`. Shares feature code with training; rejects requests carrying demographic fields |
| `contracts/` | The request both services must agree on, checked by tests on both sides |
| `examples/` | Ready-made applications for trying the API |

## Tech stack

Java 21 · Spring Boot 4 · Spring Data JPA · Flyway · Resilience4j · PostgreSQL (H2 for local dev
and tests) · springdoc OpenAPI · Python 3.12 · FastAPI · Pydantic · LightGBM · scikit-learn ·
Pandera · MLflow · JUnit 5 + MockMvc · pytest + Hypothesis · Docker Compose · GitHub Actions

## Run the full stack (Docker)

```bash
docker compose --profile train run --rm trainer   # first time: download HMDA data and train the model
docker compose up --build
```

| URL | |
|---|---|
| http://localhost:8080/swagger-ui.html | Decision API |
| http://localhost:8000/docs | ML service |
| http://localhost:5000 | MLflow runs |

To train on a bigger state: `docker compose --profile train run --rm trainer train --data-dir /data --out /artifacts --mlflow-uri http://mlflow:5000 --state GA`.

<details>
<summary><b>Installing Docker on Windows 11 Home</b></summary>

1. Task Manager → Performance → CPU should show **Virtualization: Enabled**. If it doesn't, enable
   Intel VT-x / AMD SVM in the BIOS.
2. In an **Administrator** PowerShell, run `wsl --install --no-distribution`, then reboot.
3. Run `winget install -e --id Docker.DockerDesktop` (or use the installer from docker.com), start
   Docker Desktop and wait for "Engine running".
4. Check it works: `docker version`, `docker compose version` and `docker run --rm hello-world`.

</details>

## Run without Docker

You need Java 21+ and Python 3.12+. Use three terminals, each starting at the repository root:

```bash
# 1. Train the model (downloads Delaware 2023, ~11 MB)
python -m venv ml/.venv && ml/.venv/Scripts/activate     # macOS/Linux: source ml/.venv/bin/activate
pip install -e "ml[dev]" -e "services/ml-service[dev]"
python -m fairloan.cli train

# 2. ML service (activate ml/.venv first)
cd services/ml-service && uvicorn app.main:app --host 127.0.0.1 --port 8000

# 3. Decision API (in-memory H2)
cd ruleengine && ./mvnw spring-boot:run
```

On Windows, use `.\mvnw.cmd` and call the CLI as `python -m fairloan.cli`. The generated
`fairloan.exe` launcher can mis-pass arguments under the new Python install manager.

## Try it

Each file in [examples/](examples/) is a mortgage application:

| File | Expected outcome |
|---|---|
| `approve.json` | APPROVE, score 130, no adverse reasons |
| `reject-credit.json` | REJECT by knock-out: credit score below 580 |
| `reject-weak.json` | REJECT with five specific reasons (fair credit, DTI > 43%, late payments, < 5% down, model risk) |
| `review-dti.json` | REVIEW (score between 70 and 99) |
| `review-unemployed.json` | REVIEW: needs income verification, never an automatic denial |
| `bias-pair-a.json` / `bias-pair-b.json` | Same finances, different race and sex → **identical** decisions and scores |

```bash
curl -s -X POST localhost:8080/api/v1/decisions -H 'Content-Type: application/json' -d @examples/approve.json
```

```powershell
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/decisions -ContentType 'application/json' -InFile examples/approve.json
```

Stop the ML service and send `approve.json` again: the decision becomes REVIEW with the reason
"Automated risk model unavailable; an underwriter will review this application".

## API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/decisions` | Evaluate a mortgage application and store the decision |
| `GET` | `/api/v1/decisions/{id}` | Fetch a past decision with its full trace |
| `GET` | `/api/v1/rules` | View the active rule set, thresholds and fairness warnings |
| `GET` | `/api/v1/fairness/report?attribute=RACE_ETHNICITY\|SEX` | Disparate-impact report on live decisions |
| `POST` | `:8000/v1/score` | ML approval probability (financial fields only) |

Example response for `approve.json`, from a real run against the Delaware 2023 model:

```json
{
  "decision": "APPROVE",
  "score": 130,
  "reasons": [],
  "matchedRuleIds": ["SCORE_CREDIT_EXCELLENT", "SCORE_DTI_LOW", "SCORE_NO_LATE_PAYMENTS", "SCORE_LTV_80_OR_LESS", "SCORE_MODEL_STRONG"],
  "trace": [{ "ruleId": "KO_CREDIT_BELOW_580", "matched": false, "details": "Checked CREDIT_SCORE LESS_THAN 580 (actual value: 750)" }, "…19 entries"],
  "ruleSetVersion": "mortgage-v1",
  "modelVersion": "hmda-de-2023-lgbm-1ec8beb6abbe",
  "modelApprovalProbability": 0.973613
}
```

## First results (HMDA, Delaware 2023)

These are owner-occupied, first-lien purchase and refinance applications that were approved or
denied. There are 16,504 of them; the held-out test set is 3,301. The model's AUC is **0.876**.

| Group | Historical approval | Model approval | Model AIR |
|---|---|---|---|
| White | 86.5% | 91.1% | 1.00 (reference) |
| Black or African American | 73.1% | 83.2% | 0.91 |
| Hispanic or Latino | 74.7% | 82.0% | 0.90 |

No group falls below the four-fifths line, but gaps of 8–9 points remain. At its default 0.5
threshold the model also approves more often than lenders did (87.9% vs 80.7%), which by itself
raises every ratio. Comparing at matched approval rates, testing mitigation methods and checking
for proxy features are the next step (see the roadmap).

## Design decisions

- **Race never reaches the decision path.** It is used only to *measure* outcomes. Census-tract
  demographics are excluded from the model, because they are a well-known proxy for race.
- **The model fails safe.** With no model score there is no automatic decision; the application goes to
  REVIEW. The model client pins HTTP/1.1. An end-to-end test found that the JDK client's HTTP/2
  upgrade made the Python server drop the request body, and a regression test now covers it.
- **Contracts, not assumptions.** `contracts/score-request.example.json` is checked by both the Java
  and the Python test suites. The ML service rejects unknown fields (422) instead of ignoring them.
- **Unemployment goes to human review, not automatic denial.** A hard cutoff on employment status
  ignores non-wage income and can fall harder on some groups.
- **Reasons are only recorded for factors that hurt an application**, so every denial lists
  concrete, actionable reasons instead of a generic "denied".
- **The LTV limit depends on the loan program.** It is 100% for conventional and FHA loans and 105% for
  VA and USDA loans, written as one composed `OR(…, AND(…))` condition.
- **Small groups are reported but not scored** (`fairness.min-group-size`, default 30), and "Not
  provided" is never used as the reference group.
- **Flyway owns the schema** (`ddl-auto=none`). Every decision records the rule-set and model versions
  that produced it, so past decisions can be audited after either changes.

## Testing

```bash
cd ruleengine && ./mvnw verify     # 46 tests
pytest ml                          # 21 tests
pytest services/ml-service         # 14 tests
```

- **Rule engine:** knock-outs, scoring bands, LTV-by-program, model-unavailable routing, trace generation.
- **`ProtectedAttributeFirewallTest`:** identical finances always get identical decisions and identical
  model requests, for every race/sex combination.
- **`test_firewall.py` (Hypothesis):** changing race, sex, age or tract data never changes a model score.
- **`HttpApprovalModelTest` / `MlScoringConfigTest`:** fallback on errors, the circuit breaker opening,
  the shared contract, and a real-HTTP regression test.
- **`DecisionApiIntegrationTest`:** the full Spring context with H2 and Flyway, through MockMvc.

## Troubleshooting

| Problem | Fix |
|---|---|
| Every decision is REVIEW with "risk model unavailable" | The ML service isn't reachable. Check `curl http://127.0.0.1:8000/health` and `ml.service.url` (env `ML_SERVICE_URL`) |
| ML service won't start: model not found | Train first (`python -m fairloan.cli train`) or set `MODEL_PATH` |
| Port 8080 in use | `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`. To find the process on Windows: `netstat -ano \| findstr :8080`, then `taskkill /PID <pid> /F` |
| `localhost` health checks fail on Windows | Use `127.0.0.1`. `localhost` may resolve to IPv6 while uvicorn listens on IPv4 |
| MLflow fails locally with "DLL load failed … Application Control policy" | Windows Smart App Control is blocking SQLAlchemy's compiled extension. Use the MLflow container, or train without `--mlflow-uri` |
| No `curl` on Windows | Use the `Invoke-RestMethod` commands above |

## Roadmap

- [x] Mortgage domain, HMDA-trained model, scoring service, fail-safe integration, shared contract
- [ ] Fairlearn metrics; comparison at matched approval rates; reweighing and `ExponentiatedGradient` mitigation (`ThresholdOptimizer` for research only, since it needs race at decision time)
- [ ] Proxy detection (how well can the features predict race?), fairness gate in CI, model card
- [ ] SHAP-based adverse-action reasons; DiCE counterfactuals ("what would get this approved?")
- [ ] Outcome breakdown by feature band (income, credit, DTI), and an age-band audit attribute
- [ ] Next.js + TypeScript dashboard: what-if form, decision traces, fairness charts
- [ ] Testcontainers for PostgreSQL, public demo deployment

The prototype this project grew out of (SQLite, JSON rules, a Flask audit service) is preserved on
the [`archive/legacy-prototype`](https://github.com/TaiwoAdewole32/Decision-Engine-Service/tree/archive/legacy-prototype) branch.

---

*Educational project. The thresholds are illustrative, not underwriting or legal advice.*
