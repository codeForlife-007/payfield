CREATE TABLE IF NOT EXISTS employee (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    work_mode VARCHAR(16) NOT NULL,
    salary_type VARCHAR(10) NOT NULL,
    amount NUMERIC(14,2) NOT NULL CHECK (amount > 0)
);

CREATE TABLE IF NOT EXISTS attendance (
    employee_id BIGINT REFERENCES employee(id),
    work_date DATE NOT NULL,
    status VARCHAR(10) NOT NULL CHECK (status IN ('PRESENT', 'ABSENT')),
    PRIMARY KEY (employee_id, work_date)
);

CREATE TABLE IF NOT EXISTS leave_request (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES employee(id),
    leave_date DATE NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    UNIQUE (employee_id, leave_date)
);
