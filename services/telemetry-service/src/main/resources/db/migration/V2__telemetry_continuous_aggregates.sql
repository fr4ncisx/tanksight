CREATE MATERIALIZED VIEW telemetry_flow_1m
WITH (timescaledb.continuous) AS
SELECT
    time_bucket('1 minute', sampled_at) AS bucket,
    tank_id,
    AVG(inflow_m3h) AS avg_inflow_m3h,
    AVG(outflow_m3h) AS avg_outflow_m3h,
    AVG(level_pct) AS avg_level_pct,
    COUNT(*) AS sample_count
FROM telemetry_readings
GROUP BY bucket, tank_id
WITH NO DATA;

SELECT add_continuous_aggregate_policy(
    'telemetry_flow_1m',
    start_offset => INTERVAL '1 hour',
    end_offset => INTERVAL '1 minute',
    schedule_interval => INTERVAL '1 minute',
    if_not_exists => TRUE
);
