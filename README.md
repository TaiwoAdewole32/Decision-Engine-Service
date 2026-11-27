# Fair-Loan Decision Engine

![CI](https://github.com/TaiwoAdewole32/Decision-Engine-Service/actions/workflows/ci.yml/badge.svg)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)

An explainable, fairness-audited loan decision service. Every decision comes with the exact rules
that fired, a rule-by-rule trace, and specific reasons for a denial. The service also keeps checking
whether its outcomes differ across racial, ethnic and sex groups.

## Why

For decades, Black and Hispanic applicants have been denied credit at higher rates than white
applicants with similar finances. Automated lending can repeat that pattern, often in ways nobody
can see. Removing race from the inputs does not solve it on its own: rules built on "neutral" data
like credit scores can still produce unequal results.

This project takes a three-part approach:

1. **Blind decisions.** The rule engine cannot see race, ethnicity or sex. Those fields do not
   exist in its input type, and a test proves that changing them never changes a decision.
2. **Explain everything.** Every decision stores its inputs, its rule-set version, the rules that
   matched, and a trace that includes the actual values checked. Rejections carry specific
   adverse-action reasons, as the Equal Credit Opportunity Act (Reg B) requires.
3. **Measure outcomes anyway.** Applicants can optionally self-report demographics, using HMDA-style
   categories. These are stored apart from the decision inputs and used only by the fairness audit,
   which computes approval rates, adverse impact ratios (the **four-fifths rule**), demographic
   parity gaps, and how often each group is sent to manual review.

## Architecture

```mermaid
flowchart LR
    A[POST /api/v1/decisions] --> B{Split request}
    B -- financial facts --> C[CaseData]
    B -- self-reported demographics --> D[(audit columns)]
    C --> E[RuleEngine<br/>knock-out rules → scoring rules → DecisionPolicy]
    E --> F[DecisionResult<br/>decision · score · reasons · trace]
    F --> G[(PostgreSQL<br/>Flyway-managed)]
    D --> G
    G --> H[FairnessAuditor<br/>AIR · four-fifths · parity gap]
    H --> I[GET /api/v1/fairness/report]
    E -. linted by .-> J[RuleSetLinter<br/>flags ECOA-sensitive fields]
```

| Layer | What it does |
|---|---|
| `domain.condition` | Composable `AND` / `OR` / `NOT` / comparison conditions that explain themselves |
| `domain.rule` | Priority-ordered rules, actions, and a score-to-decision policy; `DefaultLendingRules` is the versioned rule set |
| `fairness` | `FairnessAuditor` (disparate-impact metrics) and `RuleSetLinter` (static check for sensitive fields such as age) |
| `api` / `service` / `persistence` | REST controllers, RFC 9457 problem responses, JPA entities, Flyway migrations |

## Tech stack

Java 21 (records, pattern matching) · Spring Boot 4 · Spring Data JPA · Flyway · PostgreSQL (H2 for
local dev and tests) · Jakarta Validation · springdoc OpenAPI / Swagger UI · JUnit 5 + MockMvc ·
Docker / Docker Compose · GitHub Actions

## Run it

**Without Docker** (uses in-memory H2):

```bash
cd ruleengine
./mvnw spring-boot:run
```

**With PostgreSQL:**

```bash
docker compose up --build
```

Then open the Swagger UI at http://localhost:8080/swagger-ui.html.

## API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/decisions` | Evaluate an application and store the decision |
| `GET` | `/api/v1/decisions/{id}` | Fetch a past decision with its full trace |
| `GET` | `/api/v1/rules` | View the active rule set, thresholds and fairness warnings |
| `GET` | `/api/v1/fairness/report?attribute=RACE_ETHNICITY\|SEX` | Disparate-impact report |

```bash
curl -s -X POST localhost:8080/api/v1/decisions \
  -H 'Content-Type: application/json' \
  -d @ruleengine/src/main/resources/sample-input.json
```

```json
{
  "id": "6f1c…",
  "decision": "APPROVE",
  "score": 120,
  "reasons": [],
  "matchedRuleIds": ["SCORE_CREDIT_EXCELLENT", "SCORE_DTI_LOW", "SCORE_NO_LATE_PAYMENTS", "SCORE_LTI_MODEST"],
  "trace": [{ "ruleId": "KO_CREDIT_BELOW_580", "matched": false, "details": "Checked CREDIT_SCORE LESS_THAN 580 (actual value: 750)" }, "…"],
  "ruleSetVersion": "lending-v1"
}
```

A fairness report flags any group whose approval rate falls below 80% of the most-approved group's:

```json
{
  "attribute": "RACE_ETHNICITY",
  "status": "DISPARITY_DETECTED",
  "referenceGroup": "WHITE",
  "demographicParityGap": 0.25,
  "groups": [{ "group": "BLACK_OR_AFRICAN_AMERICAN", "approvalRate": 0.45, "adverseImpactRatio": 0.64, "flagged": true, "…": "…" }],
  "findings": ["RACE_ETHNICITY=BLACK_OR_AFRICAN_AMERICAN approval rate 45.0% is 64% of the reference group's (WHITE) rate, below the four-fifths threshold."]
}
```

## Design decisions

- **Unemployment goes to human review, not automatic denial.** A hard cutoff on employment status
  ignores non-wage income and can fall harder on some groups.
- **Reasons are only recorded for factors that hurt an application**, so every denial lists concrete,
  actionable reasons instead of a generic "denied".
- **Groups with too few decisions are reported but not scored** (`fairness.min-group-size`, default 30),
  so small samples don't produce false alarms. "Not provided" is never used as the comparison group.
- **Flyway owns the schema** (`ddl-auto=none`), and every decision records the rule-set version that
  produced it, so past decisions can be replayed and audited after the rules change.

## Testing

```bash
cd ruleengine && ./mvnw verify
```

- Unit tests for conditions, scoring, knock-out rules and trace generation
- `FairnessAuditorTest`: four-fifths violations, small-sample handling, reference-group selection
- `ProtectedAttributeFirewallTest`: identical finances always get identical decisions, for every race/sex combination
- `DecisionApiIntegrationTest`: full Spring context with H2 and Flyway, run through MockMvc

## Roadmap

- [ ] React + TypeScript dashboard showing decisions, traces and fairness charts
- [ ] Synthetic applicant generator that reproduces real-world score gaps, to show the audit catching disparate impact
- [ ] Proxy detection: flag features that strongly predict group membership (e.g. ZIP code)
- [ ] Rules loaded from versioned YAML/JSON, with a "what-if" endpoint that shows how a rule change would shift outcomes per group
- [ ] Testcontainers for PostgreSQL integration tests; deploy to a public demo URL

---

*Educational project. The thresholds are illustrative, not underwriting or legal advice.*
