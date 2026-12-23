CREATE TABLE payroll_job (
    id VARCHAR(36) PRIMARY KEY,
    pay_month VARCHAR(7) NOT NULL,
    scope_key VARCHAR(30) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP
);
CREATE TABLE payroll_outbox (
    job_id VARCHAR(36) PRIMARY KEY REFERENCES payroll_job(id),
    published BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX payroll_outbox_pending ON payroll_outbox(published, created_at);
CREATE TABLE payroll_result (
    job_id VARCHAR(36) NOT NULL REFERENCES payroll_job(id),
    employee_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    salary_type VARCHAR(10) NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    days INTEGER NOT NULL,
    gross NUMERIC(16,2) NOT NULL,
    PRIMARY KEY (job_id, employee_id)
);