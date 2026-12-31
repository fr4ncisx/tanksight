SELECT add_retention_policy('telemetry_readings', INTERVAL '30 days', if_not_exists => TRUE);

SELECT add_retention_policy('telemetry_flow_1m', INTERVAL '90 days', if_not_exists => TRUE);

CREATE INDEX IF NOT EXISTS idx_telemetry_outbox_published_at
    ON outbox_events (published_at)
    WHERE published_at IS NOT NULL;
