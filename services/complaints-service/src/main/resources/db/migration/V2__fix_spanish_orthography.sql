UPDATE complaint_categories
SET name = 'Baja presión',
    description = 'Caudal o presión insuficiente en red domiciliaria'
WHERE code = 'LOW_PRESSURE';

UPDATE complaint_categories
SET description = 'Coloración o sedimentos visibles en el suministro'
WHERE code = 'TURBID_WATER';

UPDATE complaint_categories
SET name = 'Pérdida en vía pública',
    description = 'Pérdida visible en vereda o calzada'
WHERE code = 'STREET_LEAK';
