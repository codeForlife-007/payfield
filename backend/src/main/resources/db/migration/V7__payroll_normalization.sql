-- Lightweight audit timestamps on core employee master table
ALTER TABLE employee ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE employee ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Normalized payroll periods (one row per month, tracks lifecycle state)
CREATE TABLE payroll_period (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pay_month VARCHAR(7) NOT NULL UNIQUE,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'FINALIZED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalized_at TIMESTAMP
);

INSERT INTO payroll_period (pay_month)
SELECT DISTINCT pay_month FROM payroll_job;

ALTER TABLE payroll_job ADD COLUMN period_id BIGINT REFERENCES payroll_period(id);

UPDATE payroll_job j
SET period_id = (
    SELECT p.id FROM payroll_period p WHERE p.pay_month = j.pay_month
);

ALTER TABLE payroll_job ALTER COLUMN period_id SET NOT NULL;
ALTER TABLE payroll_job DROP COLUMN pay_month;

-- Immutable employee salary history (preserves historical pay rates without duplicating strings)
CREATE TABLE employee_salary_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES employee(id),
    salary_type VARCHAR(10) NOT NULL,
    amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    effective_from DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX employee_salary_history_emp_idx
    ON employee_salary_history(employee_id, effective_from, id);

-- Seed current employee rates
INSERT INTO employee_salary_history (employee_id, salary_type, amount, effective_from)
SELECT e.id, e.salary_type, e.amount, CURRENT_DATE
FROM employee e;

-- Preserve any distinct historical rates from existing payroll_result rows
INSERT INTO employee_salary_history (employee_id, salary_type, amount, effective_from)
SELECT DISTINCT r.employee_id, r.salary_type, r.amount, CURRENT_DATE
FROM payroll_result r
JOIN employee e ON e.id = r.employee_id
WHERE NOT EXISTS (
    SELECT 1 FROM employee_salary_history h
    WHERE h.employee_id = r.employee_id
      AND h.salary_type = r.salary_type
      AND h.amount = r.amount
);

-- Replace denormalized payroll_result with 3NF table using strict FKs
CREATE TABLE payroll_result_v2 (
    job_id VARCHAR(36) NOT NULL REFERENCES payroll_job(id),
    employee_id BIGINT NOT NULL REFERENCES employee(id),
    salary_history_id BIGINT NOT NULL REFERENCES employee_salary_history(id),
    days INTEGER NOT NULL CHECK (days >= 0),
    gross NUMERIC(16,2) NOT NULL CHECK (gross >= 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (job_id, employee_id)
);

INSERT INTO payroll_result_v2 (job_id, employee_id, salary_history_id, days, gross)
SELECT r.job_id, r.employee_id,
    (
        SELECT MAX(h.id) FROM employee_salary_history h
        WHERE h.employee_id = r.employee_id
          AND h.salary_type = r.salary_type
          AND h.amount = r.amount
    ),
    r.days, r.gross
FROM payroll_result r
JOIN employee e ON e.id = r.employee_id;

DROP TABLE payroll_result;
ALTER TABLE payroll_result_v2 RENAME TO payroll_result;
