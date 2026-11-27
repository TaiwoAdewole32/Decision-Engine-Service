-- Mortgage inputs and the ML model's score. Nullable so decisions recorded under earlier rule sets stay valid.
ALTER TABLE decision ADD COLUMN property_value INTEGER;
ALTER TABLE decision ADD COLUMN loan_type VARCHAR(20);
ALTER TABLE decision ADD COLUMN loan_term_months INTEGER;

-- Which model produced the score (NULL when the ML service was unavailable and the case went to review).
ALTER TABLE decision ADD COLUMN model_version VARCHAR(100);
ALTER TABLE decision ADD COLUMN model_approval_probability DOUBLE PRECISION;
