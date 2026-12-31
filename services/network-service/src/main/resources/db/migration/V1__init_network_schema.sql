CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE supply_sources (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    source_type VARCHAR(32) NOT NULL,
    nominal_inflow_m3h DOUBLE PRECISION NOT NULL CHECK (nominal_inflow_m3h > 0),
    data_confidence VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE tanks (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    geometry_type VARCHAR(32) NOT NULL,
    radius_meters DOUBLE PRECISION,
    base_area_m2 DOUBLE PRECISION,
    max_height_meters DOUBLE PRECISION NOT NULL CHECK (max_height_meters > 0),
    max_capacity_m3 DOUBLE PRECISION NOT NULL CHECK (max_capacity_m3 > 0),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    baseline_inflow_m3h DOUBLE PRECISION NOT NULL CHECK (baseline_inflow_m3h >= 0),
    baseline_outflow_m3h DOUBLE PRECISION NOT NULL CHECK (baseline_outflow_m3h >= 0),
    supply_source_id UUID NOT NULL REFERENCES supply_sources(id),
    upstream_tank_id UUID REFERENCES tanks(id),
    data_confidence VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_tanks_supply_source_id ON tanks(supply_source_id);
CREATE INDEX idx_tanks_upstream_tank_id ON tanks(upstream_tank_id);

CREATE TABLE zones (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    tank_id UUID NOT NULL REFERENCES tanks(id),
    polygon geometry(Polygon, 4326) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_zones_tank_id ON zones(tank_id);
CREATE INDEX idx_zones_polygon_gist ON zones USING GIST (polygon);

CREATE TABLE alert_rules (
    id UUID PRIMARY KEY,
    rule_type VARCHAR(48) NOT NULL,
    tank_id UUID REFERENCES tanks(id),
    threshold_value DOUBLE PRECISION NOT NULL,
    window_minutes INTEGER,
    confirmation_readings INTEGER NOT NULL CHECK (confirmation_readings >= 1),
    severity VARCHAR(24) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX uq_alert_rules_global_type ON alert_rules(rule_type) WHERE tank_id IS NULL;
CREATE UNIQUE INDEX uq_alert_rules_tank_type ON alert_rules(rule_type, tank_id) WHERE tank_id IS NOT NULL;

CREATE TABLE scheduled_cuts (
    id UUID PRIMARY KEY,
    zone_id UUID NOT NULL REFERENCES zones(id),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CHECK (ends_at > starts_at)
);

CREATE INDEX idx_scheduled_cuts_zone_window ON scheduled_cuts(zone_id, starts_at, ends_at);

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

CREATE INDEX idx_outbox_unpublished ON outbox_events(created_at) WHERE published_at IS NULL;
