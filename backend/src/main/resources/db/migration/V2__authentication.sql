CREATE TABLE app_user (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(254) UNIQUE NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL CHECK (role IN ('ADMIN','HR','EMPLOYEE')),
    employee_id BIGINT UNIQUE REFERENCES employee(id),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (role <> 'EMPLOYEE' OR employee_id IS NOT NULL)
);

CREATE TABLE refresh_session (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id),
    token_hash VARCHAR(64) UNIQUE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX refresh_session_user_idx ON refresh_session(user_id);
