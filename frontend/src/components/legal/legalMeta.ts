export type LegalTabKey = 'privacy' | 'terms' | 'transparency';

export const LEGAL_ORDER: Record<LegalTabKey, number> = {
  privacy: 0,
  terms: 1,
  transparency: 2
};

export const LEGAL_TABS: ReadonlyArray<{
  key: LegalTabKey;
  to: string;
  label: string;
}> = [
  { key: 'privacy', to: '/privacy', label: 'Privacidad' },
  { key: 'terms', to: '/terms', label: 'Condiciones' },
  { key: 'transparency', to: '/transparency', label: 'Transparencia' }
];

export const LEGAL_META: Record<LegalTabKey, { title: string; subtitle: string }> = {
  privacy: {
    title: 'Política de privacidad',
    subtitle: 'Cómo cuidamos la información dentro de este proyecto independiente de demostración.'
  },
  terms: {
    title: 'Condiciones de uso',
    subtitle: 'Pautas de acceso y alcance de este proyecto independiente de monitoreo hídrico.'
  },
  transparency: {
    title: 'Transparencia y alcance de datos',
    subtitle:
      'Qué información es pública, qué datos se reservan y de dónde provienen las ubicaciones del mapa.'
  }
};

export function tabKeyForPath(pathname: string): LegalTabKey {
  const path = pathname.length > 1 ? pathname.replace(/\/+$/, '') : pathname;
  if (path === '/terms') {
    return 'terms';
  }
  if (path === '/transparency') {
    return 'transparency';
  }
  return 'privacy';
}
