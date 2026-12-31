import { describe, expect, it } from 'bun:test';
import { ApiError } from '../../src/api/client';
import { describeApiError, isRetryableError } from '../../src/api/errors';

describe('describeApiError', () => {
  it('uses a clear Spanish message by code and never exposes the backend detail', () => {
    const error = new ApiError(
      422,
      'IDENTITY_VERIFICATION_FAILED',
      'Identity data could not be verified'
    );
    expect(describeApiError(error, 'fallback')).toBe(
      'No pudimos validar tu identidad: el DNI, el nombre o la fecha de nacimiento no coinciden con el padrón. Revisalos e intentá de nuevo.'
    );
  });

  it('falls back to a Spanish message by status when the code is unknown', () => {
    const error = new ApiError(500, 'UNKNOWN', 'Internal server error');
    expect(describeApiError(error, 'fallback')).toBe(
      'Ocurrió un problema interno. Intentá de nuevo en unos segundos.'
    );
  });

  it('uses the caller fallback for non-API errors', () => {
    expect(describeApiError(new Error('network down'), 'No se pudo guardar.')).toBe(
      'No se pudo guardar.'
    );
  });

  it('classifies only transient 5xx, timeout, and network errors as retryable', () => {
    expect(isRetryableError(new ApiError(503, 'HTTP_ERROR', 'Service unavailable'))).toBe(true);
    expect(isRetryableError(new ApiError(504, 'REQUEST_TIMEOUT', 'Timeout'))).toBe(true);
    expect(isRetryableError(new TypeError('Failed to fetch'))).toBe(true);
    expect(isRetryableError(new ApiError(400, 'INVALID_REQUEST', 'Bad request'))).toBe(false);
    expect(isRetryableError(new ApiError(404, 'NOT_FOUND', 'Not found'))).toBe(false);
  });
});
