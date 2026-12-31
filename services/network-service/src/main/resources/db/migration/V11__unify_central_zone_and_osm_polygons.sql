UPDATE tanks SET latitude = -31.69096, longitude = -60.78051, updated_at = NOW() WHERE code = 'ST-C03';

UPDATE zones SET name = 'Sector Tanque Central', tank_id = (SELECT id FROM tanks WHERE code = 'ST-T01'), polygon = ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.7785,-31.654],[-60.77348,-31.65447],[-60.75689,-31.65717],[-60.75696,-31.66334],[-60.75127,-31.66747],[-60.75177,-31.67099],[-60.75309,-31.67303],[-60.755,-31.67808],[-60.76528,-31.67625],[-60.76533,-31.67462],[-60.76726,-31.67429],[-60.76859,-31.68128],[-60.77504,-31.68053],[-60.78042,-31.67968],[-60.77535,-31.6715],[-60.77091,-31.67247],[-60.77003,-31.66867],[-60.77629,-31.66762],[-60.7789,-31.66499],[-60.7785,-31.654]]]}'), 4326), updated_at = NOW() WHERE code = 'ZONE-CENTRO' AND EXISTS (SELECT 1 FROM tanks WHERE code = 'ST-T01');
UPDATE zones SET name = 'Villa Luján Oeste', tank_id = (SELECT id FROM tanks WHERE code = 'ST-C02'), polygon = ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.80683,-31.68131],[-60.80772,-31.68125],[-60.80703,-31.68034],[-60.80669,-31.67989],[-60.80722,-31.67894],[-60.80662,-31.67797],[-60.80469,-31.67681],[-60.80422,-31.67597],[-60.80377,-31.67511],[-60.80402,-31.67433],[-60.80305,-31.67368],[-60.80327,-31.67326],[-60.80274,-31.67243],[-60.80223,-31.67161],[-60.8011,-31.67003],[-60.79955,-31.66725],[-60.79936,-31.66735],[-60.79712,-31.66755],[-60.79242,-31.6686],[-60.78932,-31.66924],[-60.78583,-31.66993],[-60.78355,-31.67033],[-60.78095,-31.6708],[-60.77807,-31.67128],[-60.77586,-31.67165],[-60.77294,-31.67212],[-60.76925,-31.67277],[-60.7689,-31.6728],[-60.76972,-31.67387],[-60.77116,-31.67569],[-60.77227,-31.67706],[-60.77415,-31.67941],[-60.77511,-31.68063],[-60.77646,-31.68238],[-60.77733,-31.68348],[-60.7787,-31.68529],[-60.77954,-31.68617],[-60.77944,-31.68626],[-60.77953,-31.68625],[-60.78007,-31.68619],[-60.78053,-31.68608],[-60.78185,-31.68579],[-60.78309,-31.68556],[-60.78475,-31.68526],[-60.7884,-31.68461],[-60.78904,-31.68452],[-60.79118,-31.6841],[-60.79186,-31.684],[-60.79296,-31.68379],[-60.79452,-31.68352],[-60.79677,-31.68312],[-60.79986,-31.68257],[-60.80456,-31.68172],[-60.80683,-31.68131]]]}'), 4326), updated_at = NOW() WHERE code = 'ZONE-LUJAN-OESTE' AND EXISTS (SELECT 1 FROM tanks WHERE code = 'ST-C02');
UPDATE zones SET name = 'Barrio General Paz', tank_id = (SELECT id FROM tanks WHERE code = 'ST-T02'), polygon = ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.76726,-31.67429],[-60.76533,-31.67462],[-60.76528,-31.67625],[-60.755,-31.67808],[-60.75297,-31.6814],[-60.754,-31.6835],[-60.75993,-31.68266],[-60.7664,-31.68163],[-60.76859,-31.68128],[-60.76726,-31.67429]]]}'), 4326), updated_at = NOW() WHERE code = 'ZONE-GRAL-PAZ' AND EXISTS (SELECT 1 FROM tanks WHERE code = 'ST-T02');
UPDATE zones SET name = 'Barrio Monseñor Zazpe', tank_id = (SELECT id FROM tanks WHERE code = 'ST-T03'), polygon = ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.76859,-31.68128],[-60.75993,-31.68266],[-60.7618,-31.687],[-60.76082,-31.68973],[-60.76772,-31.68844],[-60.76958,-31.68809],[-60.76859,-31.68128]]]}'), 4326), updated_at = NOW() WHERE code = 'ZONE-ZAZPE' AND EXISTS (SELECT 1 FROM tanks WHERE code = 'ST-T03');
UPDATE zones SET name = 'Adelina Este y Sur', tank_id = (SELECT id FROM tanks WHERE code = 'ST-C01'), polygon = ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.75993,-31.68266],[-60.7518,-31.68394],[-60.74922,-31.69683],[-60.7555,-31.6975],[-60.76202,-31.69444],[-60.76082,-31.68973],[-60.7618,-31.687],[-60.75993,-31.68266]]]}'), 4326), updated_at = NOW() WHERE code = 'ZONE-ADELINA' AND EXISTS (SELECT 1 FROM tanks WHERE code = 'ST-C01');

INSERT INTO zones (id, code, name, tank_id, polygon, active, created_at, updated_at)
SELECT
    'd8f1a234-5b6c-4d7e-8f9a-0b1c2d3e4f06'::uuid,
    'ZONE-ADELINA-CO',
    'Adelina Oeste y Centro',
    t.id,
    ST_SetSRID(ST_GeomFromGeoJSON('{"type":"Polygon","coordinates":[[[-60.80683,-31.68131],[-60.77944,-31.68626],[-60.76772,-31.68844],[-60.76856,-31.69321],[-60.781,-31.6938],[-60.795,-31.6905],[-60.81174,-31.68591],[-60.80683,-31.68131]]]}'), 4326),
    TRUE,
    NOW(),
    NOW()
FROM tanks t
WHERE t.code = 'ST-C03'
  AND NOT EXISTS (SELECT 1 FROM zones WHERE code = 'ZONE-ADELINA-CO');

UPDATE scheduled_cuts
SET zone_id = (SELECT id FROM zones WHERE code = 'ZONE-CENTRO'), updated_at = NOW()
WHERE zone_id = (SELECT id FROM zones WHERE code = 'ZONE-NORTE')
  AND EXISTS (SELECT 1 FROM zones WHERE code = 'ZONE-CENTRO');

DELETE FROM zones WHERE code = 'ZONE-NORTE';
