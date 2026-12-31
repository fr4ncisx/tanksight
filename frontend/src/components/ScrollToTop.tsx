import { useEffect, useRef } from 'react';
import { useLocation } from 'react-router-dom';

function preferredScrollBehavior(): ScrollBehavior {
  if (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  ) {
    return 'auto';
  }
  return 'smooth';
}

export function ScrollToTop() {
  const { pathname, search, hash } = useLocation();
  const previousLocationRef = useRef<string | null>(null);

  useEffect(() => {
    const currentLocation = `${pathname}${search}${hash}`;
    if (previousLocationRef.current === null) {
      previousLocationRef.current = currentLocation;
      return;
    }
    if (previousLocationRef.current === currentLocation) {
      return;
    }
    previousLocationRef.current = currentLocation;

    const behavior = preferredScrollBehavior();

    if (hash) {
      const target = document.getElementById(hash.slice(1));
      if (target && typeof target.scrollIntoView === 'function') {
        target.scrollIntoView({ behavior });
        return;
      }
    }

    if (pathname === '/' && new URLSearchParams(search).has('zone')) {
      const mapSection = document.getElementById('mapa');
      if (mapSection && typeof mapSection.scrollIntoView === 'function') {
        mapSection.scrollIntoView({ behavior });
        return;
      }
    }

    if (typeof window.scrollTo === 'function') {
      window.scrollTo({ top: 0, left: 0, behavior });
    }
  }, [pathname, search, hash]);

  return null;
}
