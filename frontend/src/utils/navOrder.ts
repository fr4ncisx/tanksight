export type NavKey = 'map' | 'cuts' | 'flow' | 'help' | 'operations';

function normalizePath(pathname: string): string {
  return pathname.length > 1 ? pathname.replace(/\/+$/, '') : pathname;
}

export function navKeyForPath(pathname: string): NavKey | null {
  const path = normalizePath(pathname);
  if (path === '/' || path === '/tanks') {
    return 'map';
  }
  if (path === '/cuts') {
    return 'cuts';
  }
  if (path === '/flows' || path === '/flow') {
    return 'flow';
  }
  if (path === '/help') {
    return 'help';
  }
  if (
    path === '/operator' ||
    path.startsWith('/operator/') ||
    path === '/crew' ||
    path.startsWith('/crew/') ||
    path === '/admin' ||
    path.startsWith('/admin/')
  ) {
    return 'operations';
  }
  return null;
}

const NAV_ORDER: Record<NavKey, number> = {
  map: 0,
  cuts: 1,
  flow: 2,
  help: 3,
  operations: 4
};

export function navOrderForPath(pathname: string): number | null {
  const key = navKeyForPath(pathname);
  return key === null ? null : NAV_ORDER[key];
}
