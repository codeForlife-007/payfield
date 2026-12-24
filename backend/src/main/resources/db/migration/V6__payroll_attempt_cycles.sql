ALTER TABLE payroll_job ADD COLUMN cycle_attempts INTEGER NOT NULL DEFAULT 0;
UPDATE payroll_job SET cycle_attempts = CASE WHEN attempts > 3 THEN 3 ELSE attempts END
WHERE status IN ('PROCESSING', 'FAILED');