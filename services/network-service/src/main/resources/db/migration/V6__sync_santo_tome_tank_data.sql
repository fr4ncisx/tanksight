UPDATE tanks
SET name = 'Cisterna Sur (Maciá y Zavalla, al 4100)',
    base_area_m2 = 1750.0,
    max_height_meters = 4.0,
    max_capacity_m3 = 7000.0,
    updated_at = NOW()
WHERE code = 'CIST-SUR';

UPDATE tanks
SET supply_source_id = (SELECT id FROM supply_sources WHERE code = 'SRC-ACUEDUCTO-ARIJON'),
    updated_at = NOW()
WHERE code = 'TANK-GRAL-PAZ'
  AND EXISTS (SELECT 1 FROM supply_sources WHERE code = 'SRC-ACUEDUCTO-ARIJON');

UPDATE tanks
SET name = 'Tanque Monseñor Zazpe (H. Yrigoyen 3900)',
    supply_source_id = (SELECT id FROM supply_sources WHERE code = 'SRC-ACUEDUCTO-ARIJON'),
    updated_at = NOW()
WHERE code = 'TANK-ZAZPE'
  AND EXISTS (SELECT 1 FROM supply_sources WHERE code = 'SRC-ACUEDUCTO-ARIJON');

UPDATE tanks
SET name = 'Cisterna Luján Oeste (planta propia)',
    updated_at = NOW()
WHERE code = 'CIST-LUJAN-OESTE';

INSERT INTO tanks (
    id,
    code,
    name,
    geometry_type,
    radius_meters,
    base_area_m2,
    max_height_meters,
    max_capacity_m3,
    latitude,
    longitude,
    baseline_inflow_m3h,
    baseline_outflow_m3h,
    supply_source_id,
    upstream_tank_id,
    data_confidence,
    active,
    created_at,
    updated_at
)
SELECT
    'b6e8c412-7d3a-4c9e-9b2f-1a2b3c4d5e06'::uuid,
    'CIST-ADELINA-CO',
    'Cisterna Adelina Centro Oeste (Vélez Sarsfield y Chapeaurouge)',
    'PRISMATIC',
    NULL,
    50.0,
    3.0,
    150.0,
    -31.687,
    -60.788,
    45.0,
    40.0,
    s.id,
    NULL,
    'ESTIMATED',
    TRUE,
    NOW(),
    NOW()
FROM supply_sources s
WHERE s.code = 'SRC-ACUEDUCTO-ARIJON'
  AND NOT EXISTS (SELECT 1 FROM tanks WHERE code = 'CIST-ADELINA-CO');
