CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(160) NOT NULL UNIQUE,
    dni VARCHAR(16) UNIQUE,
    customer_number VARCHAR(32),
    full_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_users_created_at ON users (created_at DESC);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE identity_verifications (
    id UUID PRIMARY KEY,
    dni VARCHAR(16) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    birth_date DATE NOT NULL,
    customer_number VARCHAR(32) NOT NULL,
    address VARCHAR(200) NOT NULL,
    zone_code VARCHAR(64) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ
);

CREATE INDEX idx_identity_verifications_expires_at ON identity_verifications (expires_at);

CREATE TABLE customer_registry (
    customer_number VARCHAR(32) PRIMARY KEY,
    dni VARCHAR(16) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    address VARCHAR(200) NOT NULL,
    zone_code VARCHAR(64) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_customer_registry_dni ON customer_registry (dni);
