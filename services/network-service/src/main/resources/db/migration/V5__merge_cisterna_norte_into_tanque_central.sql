UPDATE tanks
SET name = 'Tanque Central · Cisterna Norte (J. J. Paso y 7 de Marzo)',
    latitude = -31.66512,
    longitude = -60.77612,
    baseline_inflow_m3h = 380.0,
    baseline_outflow_m3h = 355.0,
    upstream_tank_id = NULL,
    data_confidence = 'VERIFIED',
    updated_at = NOW()
WHERE code = 'TANK-CENTRAL';

UPDATE zones
SET tank_id = (SELECT id FROM tanks WHERE code = 'TANK-CENTRAL'),
    updated_at = NOW()
WHERE tank_id = (SELECT id FROM tanks WHERE code = 'CIST-NORTE');

UPDATE tanks
SET upstream_tank_id = (SELECT id FROM tanks WHERE code = 'TANK-CENTRAL'),
    updated_at = NOW()
WHERE upstream_tank_id = (SELECT id FROM tanks WHERE code = 'CIST-NORTE');

UPDATE alert_rules
SET tank_id = (SELECT id FROM tanks WHERE code = 'TANK-CENTRAL'),
    updated_at = NOW()
WHERE tank_id = (SELECT id FROM tanks WHERE code = 'CIST-NORTE');

DELETE FROM tanks WHERE code = 'CIST-NORTE';
