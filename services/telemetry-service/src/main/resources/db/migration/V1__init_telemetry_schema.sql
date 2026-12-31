CREATE EXTENSION IF NOT EXISTS timescaledb;

CREATE TABLE telemetry_readings (
    tank_id UUID NOT NULL,
    sampled_at TIMESTAMPTZ NOT NULL,
    reading_id UUID NOT NULL,
    tank_code VARCHAR(64) NOT NULL,
    inflow_m3h DOUBLE PRECISION NOT NULL CHECK (inflow_m3h >= 0),
    outflow_m3h DOUBLE PRECISION NOT NULL CHECK (outflow_m3h >= 0),
    inflow_ls DOUBLE PRECISION NOT NULL CHECK (inflow_ls >= 0),
    outflow_ls DOUBLE PRECISION NOT NULL CHECK (outflow_ls >= 0),
    level_meters DOUBLE PRECISION NOT NULL CHECK (level_meters >= 0),
    level_pct DOUBLE PRECISION NOT NULL CHECK (level_pct >= 0 AND level_pct <= 100),
    volume_m3 DOUBLE PRECISION NOT NULL CHECK (volume_m3 >= 0),
    max_capacity_m3 DOUBLE PRECISION NOT NULL CHECK (max_capacity_m3 > 0),
    eta_minutes DOUBLE PRECISION,
    net_flow_m3h DOUBLE PRECISION NOT NULL,
    source VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tank_id, sampled_at)
);

SELECT create_hypertable('telemetry_readings', by_range('sampled_at'), if_not_exists => TRUE);

CREATE INDEX idx_telemetry_sampled_at_desc ON telemetry_readings (sampled_at DESC);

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

CREATE INDEX idx_telemetry_outbox_unpublished ON outbox_events(created_at) WHERE published_at IS NULL;
