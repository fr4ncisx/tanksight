import { ApiError } from './client';

const ERROR_MESSAGES: Record<string, string> = {
  INVALID_CREDENTIALS: 'El correo, DNI o la contraseña no son correctos. Revisá los datos e intentá de nuevo.',
  LOGIN_TEMPORARILY_LOCKED:
    'Demasiados intentos fallidos para esta cuenta. Esperá unos minutos e intentá nuevamente.',
  EMAIL_REQUIRED: 'Ingresá un correo electrónico.',
  EMAIL_INVALID: 'Ingresá un correo electrónico válido.',
  DNI_INVALID: 'El DNI debe tener 7 u 8 números, sin puntos.',
  PHONE_INVALID: 'Ingresá un número de celular válido (entre 8 y 15 dígitos).',
  TERMS_NOT_ACCEPTED: 'Debés aceptar las Condiciones de uso y la Política de privacidad.',
  TRUTH_DECLARATION_REQUIRED: 'Confirmá la declaración de veracidad para crear la cuenta.',
  CUSTOMER_NUMBER_REQUIRED: 'Ingresá el número de cliente.',
  CUSTOMER_NUMBER_INVALID: 'El número de cliente debe contener solo números.',
  PASSWORD_TOO_SHORT:
    'La contraseña debe tener al menos 10 caracteres e incluir mayúscula, minúscula, número y símbolo.',
  PASSWORD_WEAK:
    'La contraseña debe incluir al menos una mayúscula, una minúscula, un número y un símbolo.',
  IDENTITY_VERIFICATION_FAILED:
    'No pudimos validar tu identidad: el DNI, el nombre o la fecha de nacimiento no coinciden con el padrón. Revisalos e intentá de nuevo.',
  CUSTOMER_MISMATCH:
    'El número de cliente no coincide con el DNI ingresado. Revisá los datos e intentá de nuevo.',
  USER_ALREADY_EXISTS:
    'Ya existe una cuenta con ese correo o DNI. Iniciá sesión o usá otro correo.',
  VERIFICATION_TOKEN_INVALID: 'La validación venció o ya se usó. Volvé a validar tus datos.',
  USER_NOT_FOUND: 'No encontramos el usuario solicitado. Recargá la página e intentá de nuevo.',
  ALERT_NOT_FOUND: 'La alerta ya no existe o fue actualizada. Recargá la vista e intentá de nuevo.',
  COMPLAINT_NOT_FOUND:
    'El reclamo ya no existe o no está disponible. Recargá la vista e intentá de nuevo.',
  TANK_NOT_FOUND: 'El tanque seleccionado ya no existe. Recargá la vista e intentá de nuevo.',
  ZONE_NOT_FOUND: 'La zona seleccionada ya no existe. Recargá la vista e intentá de nuevo.',
  TANK_CODE_CONFLICT: 'Ya existe un tanque con ese código. Probá con otro código.',
  ZONE_CODE_CONFLICT: 'Ya existe una zona con ese código. Probá con otro código.',
  SUPPLY_SOURCE_CODE_CONFLICT: 'Ya existe una fuente con ese código. Probá con otro código.',
  CATEGORY_CODE_CONFLICT: 'Ya existe una categoría con ese código. Probá con otro código.',
  ALERT_RULE_NOT_FOUND: 'La regla de alerta ya no existe. Recargá la vista e intentá de nuevo.',
  INVALID_CODE: 'El código es obligatorio. Completalo e intentá de nuevo.',
  INVALID_ALERT_RULE: 'La regla de alerta está incompleta. Revisá los datos e intentá de nuevo.',
  INVALID_REQUEST: 'Revisá los datos ingresados: falta completar algún campo o tiene un formato inválido.',
  INVALID_SAMPLE: 'La lectura de telemetría tiene valores inválidos.',
  TANK_INACTIVE_OR_MISSING: 'El tanque no está activo o no existe.',
  VALIDATION_ERROR:
    'Revisá los datos ingresados: falta completar algún campo o tiene un formato inválido.',
  RATE_LIMIT_EXCEEDED: 'Hiciste demasiados intentos seguidos. Esperá un minuto y volvé a intentar.',
  SERVICE_UNAVAILABLE:
    'El servicio no está disponible temporalmente. Intentá nuevamente en unos segundos.',
  REQUEST_TIMEOUT: 'El servicio no respondió a tiempo. Verificá tu conexión o intentá nuevamente.',
  INTERNAL_ERROR: 'Ocurrió un problema interno. Intentá de nuevo en unos segundos.'
};

function messageForStatus(status: number): string | null {
  if (status === 400) {
    return 'La solicitud no es válida. Revisá los datos e intentá de nuevo.';
  }
  if (status === 401) {
    return 'Tu sesión venció. Volvé a iniciar sesión.';
  }
  if (status === 403) {
    return 'No tenés permiso para realizar esta acción.';
  }
  if (status === 404) {
    return 'No encontramos el recurso solicitado. Recargá la página e intentá de nuevo.';
  }
  if (status === 409) {
    return 'La operación entra en conflicto con datos existentes. Recargá la vista e intentá de nuevo.';
  }
  if (status === 422) {
    return 'No pudimos procesar los datos ingresados. Revisalos e intentá de nuevo.';
  }
  if (status === 429) {
    return 'Hiciste demasiados intentos seguidos. Esperá un minuto y volvé a intentar.';
  }
  if (status >= 500) {
    return 'Ocurrió un problema interno. Intentá de nuevo en unos segundos.';
  }
  return null;
}

export function isRetryableError(err: unknown): boolean {
  if (err instanceof ApiError) {
    return err.status >= 500 || err.code === 'REQUEST_TIMEOUT';
  }
  return err instanceof TypeError;
}

export function describeApiError(err: unknown, fallback: string): string {
  if (!(err instanceof ApiError)) {
    return fallback;
  }
  return ERROR_MESSAGES[err.code] ?? messageForStatus(err.status) ?? fallback;
}
