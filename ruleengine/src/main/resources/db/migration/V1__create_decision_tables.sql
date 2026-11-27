-- Works on PostgreSQL and on H2 (MODE=PostgreSQL) used for local dev and tests.

CREATE TABLE decision (
    id                 UUID PRIMARY KEY,
    decided_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    rule_set_version   VARCHAR(50)  NOT NULL,
    applicant_id       VARCHAR(100) NOT NULL,
    age                INTEGER      NOT NULL,
    income             INTEGER      NOT NULL,
    credit_score       INTEGER      NOT NULL,
    debt_to_income     DOUBLE PRECISION NOT NULL,
    has_late_payments  BOOLEAN      NOT NULL,
    requested_amount   INTEGER      NOT NULL,
    loan_purpose       VARCHAR(40)  NOT NULL,
    employment_status  VARCHAR(40)  NOT NULL,
    outcome            VARCHAR(10)  NOT NULL,
    score              INTEGER      NOT NULL,
    race_ethnicity     VARCHAR(60)  NOT NULL,
    sex                VARCHAR(20)  NOT NULL
);

CREATE INDEX idx_decision_decided_at ON decision (decided_at);

CREATE TABLE decision_reason (
    decision_id UUID         NOT NULL REFERENCES decision (id) ON DELETE CASCADE,
    position    INTEGER      NOT NULL,
    reason      VARCHAR(500) NOT NULL,
    PRIMARY KEY (decision_id, position)
);

CREATE TABLE decision_matched_rule (
    decision_id UUID         NOT NULL REFERENCES decision (id) ON DELETE CASCADE,
    position    INTEGER      NOT NULL,
    rule_id     VARCHAR(100) NOT NULL,
    PRIMARY KEY (decision_id, position)
);

CREATE TABLE decision_trace (
    decision_id UUID          NOT NULL REFERENCES decision (id) ON DELETE CASCADE,
    position    INTEGER       NOT NULL,
    rule_id     VARCHAR(100)  NOT NULL,
    matched     BOOLEAN       NOT NULL,
    details     VARCHAR(2000) NOT NULL,
    PRIMARY KEY (decision_id, position)
);
