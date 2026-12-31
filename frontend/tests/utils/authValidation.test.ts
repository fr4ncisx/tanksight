import { describe, expect, it } from 'bun:test';
import {
  evaluatePassword,
  parseBirthParts,
  phoneDigitCount,
  redirectPathForUser
} from '../../src/utils/authValidation';
import type { UserSummary } from '../../src/types/identity';

function userWithRole(role: string): UserSummary {
  return {
    id: 'u1',
    email: 'a@example.com',
    fullName: 'Test',
    roles: [role],
    customerNumber: null,
    enabled: true
  };
}

describe('authValidation', () => {
  it('evaluates password strength levels and phone digits', () => {
    expect(evaluatePassword('abc').strengthTone).toBe('weak');
    expect(evaluatePassword('abcdefghij').strengthTone).toBe('weak');
    expect(evaluatePassword('Abcdefghij').strengthTone).toBe('fair');
    expect(evaluatePassword('Abcdefghi1').strengthTone).toBe('strong');
    expect(evaluatePassword('Abcdefghi1!').allMet).toBe(true);
    expect(phoneDigitCount('+54 9 342 512-3456')).toBe(13);
  });

  it('routes users by highest-privilege role', () => {
    expect(redirectPathForUser(userWithRole('ADMIN'))).toBe('/admin');
    expect(redirectPathForUser(userWithRole('OPERATOR'))).toBe('/operator');
    expect(redirectPathForUser(userWithRole('CREW'))).toBe('/crew');
    expect(redirectPathForUser(userWithRole('CITIZEN'))).toBe('/citizen');
  });

  it('validates split birth date parts', () => {
    expect(parseBirthParts('', '', '').iso).toBeNull();
    expect(parseBirthParts('12', '04', '90').iso).toBeNull();
    expect(parseBirthParts('31', '02', '1990').error).toContain('no existe');
    expect(parseBirthParts('01', '01', '2999').iso).toBeNull();
    expect(parseBirthParts('15', '04', '1988').iso).toBe('1988-04-15');
  });
});
