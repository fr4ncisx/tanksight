UPDATE alerts
SET public_message = 'Disminución del caudal de ingreso en la red de la zona'
WHERE public_message = 'Disminucion del caudal de ingreso en la red de la zona';

UPDATE alerts
SET public_message = 'Servicio interrumpido o presión crítica detectada en la zona'
WHERE public_message = 'Servicio interrumpido o presion critica detectada en la zona';

UPDATE alerts
SET public_message = 'Múltiples reclamos en la zona'
WHERE public_message = 'Multiples reclamos ciudadanos detectados en la zona';

UPDATE alerts
SET public_message = 'Riesgo de baja reserva hídrica en la zona'
WHERE public_message = 'Riesgo de baja reserva hidrica en la zona';

UPDATE alerts
SET public_message = 'Interrupción de suministro detectada en la zona'
WHERE public_message = 'Interrupcion de suministro detectada en la zona';
