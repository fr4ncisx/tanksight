import type { ReactNode } from 'react';

export type DropdownKey = 'operations' | 'profile' | 'notices';

export interface NavEntry {
  key: string;
  label: string;
  description?: string;
  icon: ReactNode;
  to: string;
  end?: boolean;
}

export interface ProfileNavItem {
  to: string;
  label: string;
  icon: ReactNode;
}

export function initialsOf(fullName: string): string {
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'TS';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}
