CREATE TABLE alerts (
    id UUID PRIMARY KEY,
    scope_type VARCHAR(16) NOT NULL,
    scope_id UUID NOT NULL,
    tank_code VARCHAR(64),
    zone_id UUID,
    zone_code VARCHAR(64),
    zone_name VARCHAR(160),
    rule_type VARCHAR(48) NOT NULL,
    severity VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL,
    derived_zone_status VARCHAR(32) NOT NULL,
    observed_value DOUBLE PRECISION NOT NULL,
    threshold_value DOUBLE PRECISION NOT NULL,
    message VARCHAR(500) NOT NULL,
    public_message VARCHAR(300) NOT NULL,
    opened_at TIMESTAMPTZ NOT NULL,
    acknowledged_at TIMESTAMPTZ,
    acknowledged_by VARCHAR(128),
    resolved_at TIMESTAMPTZ,
    resolved_by VARCHAR(128),
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX uq_alerts_active_scope_rule
    ON alerts (scope_type, scope_id, rule_type)
    WHERE status IN ('OPEN', 'ACKNOWLEDGED');

CREATE INDEX idx_alerts_status_opened ON alerts (status, opened_at DESC);
CREATE INDEX idx_alerts_zone_id ON alerts (zone_id);

CREATE TABLE rule_evaluation_states (
    scope_type VARCHAR(16) NOT NULL,
    scope_id UUID NOT NULL,
    rule_type VARCHAR(48) NOT NULL,
    consecutive_breaches INTEGER NOT NULL DEFAULT 0,
    consecutive_normals INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (scope_type, scope_id, rule_type)
);

CREATE TABLE complaint_window_events (
    event_id UUID PRIMARY KEY,
    zone_id UUID NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_complaint_window_zone_time ON complaint_window_events (zone_id, occurred_at DESC);

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(120) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL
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

CREATE INDEX idx_alerting_outbox_unpublished ON outbox_events(created_at) WHERE published_at IS NULL;
