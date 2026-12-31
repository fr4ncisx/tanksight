import type { UserSummary } from '../types/identity';

export interface PasswordRule {
  id: string;
  label: string;
  met: boolean;
}

export function evaluatePassword(raw: string): {
  rules: PasswordRule[];
  score: number;
  strengthLabel: string;
  strengthTone: 'weak' | 'fair' | 'strong' | 'excellent';
  allMet: boolean;
} {
  const rules: PasswordRule[] = [
    { id: 'length', label: 'Al menos 10 caracteres', met: raw.length >= 10 },
    { id: 'upper', label: 'Una letra mayúscula', met: /[A-Z]/.test(raw) },
    { id: 'lower', label: 'Una letra minúscula', met: /[a-z]/.test(raw) },
    { id: 'digit', label: 'Un número', met: /[0-9]/.test(raw) },
    { id: 'symbol', label: 'Un símbolo', met: /[^A-Za-z0-9\s]/.test(raw) }
  ];
  const score = rules.filter((r) => r.met).length;
  const allMet = score === rules.length;
  if (score <= 2) {
    return { rules, score, strengthLabel: 'Débil', strengthTone: 'weak', allMet };
  }
  if (score <= 3) {
    return { rules, score, strengthLabel: 'Media', strengthTone: 'fair', allMet };
  }
  if (score === 4) {
    return { rules, score, strengthLabel: 'Buena', strengthTone: 'strong', allMet };
  }
  return { rules, score, strengthLabel: 'Fuerte', strengthTone: 'excellent', allMet };
}

export function redirectPathForUser(user: UserSummary): string {
  if (user.roles.includes('ADMIN')) return '/admin';
  if (user.roles.includes('OPERATOR')) return '/operator';
  if (user.roles.includes('CREW')) return '/crew';
  return '/citizen';
}

export function phoneDigitCount(raw: string): number {
  return raw.replace(/\D/g, '').length;
}

export function todayIso(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function parseBirthParts(
  dayRaw: string,
  monthRaw: string,
  yearRaw: string
): { iso: string | null; error?: string } {
  const dayClean = dayRaw.replace(/\D/g, '');
  const monthClean = monthRaw.replace(/\D/g, '');
  const yearClean = yearRaw.replace(/\D/g, '');
  if (!dayClean && !monthClean && !yearClean) {
    return { iso: null, error: 'Completá el día, mes y año de nacimiento.' };
  }
  if (!dayClean || !monthClean || yearClean.length !== 4) {
    return {
      iso: null,
      error: 'Ingresá día, mes y año de 4 dígitos (por ejemplo: 15 / 04 / 1951).'
    };
  }
  const day = Number(dayClean);
  const month = Number(monthClean);
  const year = Number(yearClean);
  const currentYear = new Date().getFullYear();
  if (month < 1 || month > 12 || day < 1 || day > 31 || year < 1900 || year > currentYear) {
    return { iso: null, error: 'Revisá el día, mes y año de nacimiento.' };
  }
  const check = new Date(year, month - 1, day);
  if (
    check.getFullYear() !== year ||
    check.getMonth() !== month - 1 ||
    check.getDate() !== day
  ) {
    return { iso: null, error: 'Esa fecha no existe en el calendario.' };
  }
  const iso = `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
  if (iso > todayIso()) {
    return { iso: null, error: 'La fecha de nacimiento no puede ser futura.' };
  }
  return { iso };
}
