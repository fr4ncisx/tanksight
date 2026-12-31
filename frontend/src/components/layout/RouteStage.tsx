import { useState, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { navOrderForPath } from '../../utils/navOrder';

type RouteDirection = 'none' | 'forward' | 'backward' | 'vertical';

function isLegalPath(pathname: string): boolean {
  const path = pathname.length > 1 ? pathname.replace(/\/+$/, '') : pathname;
  return path === '/privacy' || path === '/terms' || path === '/transparency';
}

export function RouteStage({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();
  const [transition, setTransition] = useState<{ pathname: string; direction: RouteDirection }>({
    pathname,
    direction: 'none'
  });

  if (transition.pathname !== pathname) {
    const prevOrder = navOrderForPath(transition.pathname);
    const nextOrder = navOrderForPath(pathname);
    const stayingInLegal = isLegalPath(transition.pathname) && isLegalPath(pathname);
    let direction: RouteDirection = 'vertical';
    if (stayingInLegal) {
      direction = 'none';
    } else if (prevOrder !== null && nextOrder !== null) {
      if (prevOrder === nextOrder) {
        direction = 'none';
      } else {
        direction = nextOrder > prevOrder ? 'forward' : 'backward';
      }
    }
    setTransition({ pathname, direction });
  }

  const stageOrder = navOrderForPath(pathname);
  const stageKey = isLegalPath(pathname)
    ? 'legal'
    : stageOrder !== null
      ? `nav-${stageOrder}`
      : pathname;
  const stageClass =
    transition.direction === 'forward'
      ? 'route-stage is-forward'
      : transition.direction === 'backward'
        ? 'route-stage is-backward'
        : transition.direction === 'vertical'
          ? 'route-stage is-vertical'
          : 'route-stage';

  return (
    <div key={stageKey} className={stageClass}>
      {children}
    </div>
  );
}
