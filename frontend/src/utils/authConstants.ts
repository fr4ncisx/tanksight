export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const LOOKUP_DEBOUNCE_MS = 900;
export const LOOKUP_AUTO_MIN_DIGITS = 8;

export const SECTORS = [
  { code: 'ZONE-CENTRO', label: 'Centro y Norte' },
  { code: 'ZONE-GRAL-PAZ', label: 'Barrio General Paz' },
  { code: 'ZONE-LUJAN-OESTE', label: 'Villa Luján Oeste' },
  { code: 'ZONE-ZAZPE', label: 'Barrio Monseñor Zazpe' },
  { code: 'ZONE-ADELINA', label: 'Adelina Este y Sur' },
  { code: 'ZONE-ADELINA-CO', label: 'Adelina Oeste y Centro' }
] as const;

export const SECTOR_LABELS: Record<string, string> = Object.fromEntries(
  SECTORS.map((item) => [item.code, item.label])
);

export const CONTACT_CHANNELS = [
  { value: 'EMAIL', label: 'Correo electrónico' },
  { value: 'WHATSAPP', label: 'WhatsApp' },
  { value: 'SMS', label: 'SMS' }
] as const;

export const SUPPLY_RELATIONSHIPS = [
  { value: 'OWNER', label: 'Titular' },
  { value: 'TENANT', label: 'Inquilino' },
  { value: 'FAMILY', label: 'Familiar' },
  { value: 'REPRESENTATIVE', label: 'Representante' }
] as const;

export const CONNECTION_TYPES = [
  { value: 'RESIDENTIAL', label: 'Residencial' },
  { value: 'COMMERCIAL', label: 'Comercial' },
  { value: 'INSTITUTIONAL', label: 'Institucional' }
] as const;

export const REGISTER_FIELD_ORDER = [
  { key: 'customerNumber', id: 'verify-customer' },
  { key: 'firstName', id: 'reg-first-name' },
  { key: 'lastName', id: 'reg-last-name' },
  { key: 'dni', id: 'verify-dni' },
  { key: 'birthDate', id: 'verify-birth-day' },
  { key: 'email', id: 'reg-email' },
  { key: 'emailConfirm', id: 'reg-email-confirm' },
  { key: 'phone', id: 'reg-phone' },
  { key: 'streetName', id: 'reg-street' },
  { key: 'streetNumber', id: 'reg-street-number' },
  { key: 'sectorCode', id: 'reg-sector' },
  { key: 'password', id: 'reg-password' },
  { key: 'passwordConfirm', id: 'reg-password-confirm' },
  { key: 'termsAccepted', id: 'reg-terms' },
  { key: 'truthDeclared', id: 'reg-truth' }
] as const;

export const LOGIN_FIELD_ORDER = [
  { key: 'identifier', id: 'login-identifier' },
  { key: 'password', id: 'login-password' }
] as const;
