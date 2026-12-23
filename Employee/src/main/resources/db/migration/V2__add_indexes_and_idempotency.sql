CREATE INDEX idx_employees_dept ON employees(dept);
CREATE INDEX idx_employees_gender ON employees(gender);
CREATE INDEX idx_employees_salary ON employees(salary);

CREATE TABLE idempotency_records (
    idempotency_key VARCHAR(255) PRIMARY KEY,
    request_hash VARCHAR(64) NOT NULL,
    status_code INT NOT NULL,
    response_body TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL
);
