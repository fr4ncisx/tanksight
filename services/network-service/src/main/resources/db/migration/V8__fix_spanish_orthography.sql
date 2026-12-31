UPDATE supply_sources
SET name = 'Acueducto Desvío Arijón',
    updated_at = NOW()
WHERE code = 'SRC-ACUEDUCTO-ARIJON';

UPDATE zones
SET name = 'Barrio Monseñor Zazpe',
    updated_at = NOW()
WHERE code = 'ZONE-ZAZPE';

UPDATE zones
SET name = 'Villa Luján Oeste',
    updated_at = NOW()
WHERE code = 'ZONE-LUJAN-OESTE';

UPDATE scheduled_cuts
SET reason = 'Mantenimiento preventivo de válvula reguladora en red sur',
    updated_at = NOW()
WHERE reason = 'Mantenimiento preventivo de valvula reguladora en red sur';
