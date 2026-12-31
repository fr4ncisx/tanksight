UPDATE tanks
SET geometry_type = 'PRISMATIC',
    radius_meters = NULL,
    base_area_m2 = 1050.0,
    max_height_meters = 4.0,
    max_capacity_m3 = 4200.0,
    updated_at = NOW()
WHERE code = 'TANK-CENTRAL';
