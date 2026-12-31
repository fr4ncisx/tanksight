CREATE TABLE complaint_categories (
    id UUID PRIMARY KEY,
    code VARCHAR(48) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(300) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE complaints (
    id UUID PRIMARY KEY,
    citizen_user_id UUID NOT NULL,
    customer_number VARCHAR(64) NOT NULL,
    address_snapshot VARCHAR(240) NOT NULL,
    zone_id UUID NOT NULL,
    zone_code VARCHAR(64) NOT NULL,
    category_id UUID NOT NULL REFERENCES complaint_categories(id),
    category_code VARCHAR(48) NOT NULL,
    category_name VARCHAR(120) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_complaints_citizen_created ON complaints(citizen_user_id, created_at DESC);
CREATE INDEX idx_complaints_status_created ON complaints(status, created_at DESC);
CREATE INDEX idx_complaints_zone_id ON complaints(zone_id);

CREATE TABLE crew_assignments (
    id UUID PRIMARY KEY,
    complaint_id UUID NOT NULL UNIQUE REFERENCES complaints(id),
    crew_user_id UUID NOT NULL,
    assigned_by VARCHAR(128) NOT NULL,
    status VARCHAR(24) NOT NULL,
    resolution_notes VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_assignments_crew_user ON crew_assignments(crew_user_id, created_at DESC);

CREATE TABLE complaint_audit_log (
    id UUID PRIMARY KEY,
    complaint_id UUID NOT NULL REFERENCES complaints(id),
    actor_id VARCHAR(128) NOT NULL,
    from_status VARCHAR(24),
    to_status VARCHAR(24) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    topic VARCHAR(128) NOT NULL,
    event_key VARCHAR(128) NOT NULL,
    event_type VARCHAR(120) NOT NULL,
    correlation_id VARCHAR(128) NOT NULL,
    payload_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_complaints_outbox_unpublished ON outbox_events(created_at) WHERE published_at IS NULL;
