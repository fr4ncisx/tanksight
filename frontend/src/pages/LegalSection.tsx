import { useState } from 'react';
import { ArrowLeft } from 'lucide-react';
import { Link, useLocation } from 'react-router-dom';
import {
  LEGAL_META,
  LEGAL_ORDER,
  LEGAL_TABS,
  tabKeyForPath,
  type LegalTabKey
} from '../components/legal/legalMeta';
import { LegalTabIcon } from '../components/legal/LegalTabIcon';
import { PrivacyContent } from '../components/legal/PrivacyContent';
import { TermsContent } from '../components/legal/TermsContent';
import { TransparencyContent } from '../components/legal/TransparencyContent';
import { useSlidingPill } from '../hooks/useSlidingPill';

export type { LegalTabKey };

function LegalSectionView({ active }: { active: LegalTabKey }) {
  const [tabState, setTabState] = useState<{
    active: LegalTabKey;
    direction: 'none' | 'forward' | 'backward';
  }>({ active, direction: 'none' });

  if (tabState.active !== active) {
    const prevOrder = LEGAL_ORDER[tabState.active];
    const nextOrder = LEGAL_ORDER[active];
    setTabState({
      active,
      direction: nextOrder > prevOrder ? 'forward' : 'backward'
    });
  }

  const { containerRef, registerItem, pill } = useSlidingPill<LegalTabKey>(active);
  const meta = LEGAL_META[active];
  const bodyClass =
    tabState.direction === 'forward'
      ? 'legal-body is-forward'
      : tabState.direction === 'backward'
        ? 'legal-body is-backward'
        : 'legal-body';

  return (
    <main id="main-content" tabIndex={-1} className="legal-shell">
      <div className="legal-header">
        <div className="legal-header-copy">
          <h1>{meta.title}</h1>
          <p className="muted">{meta.subtitle}</p>
        </div>
        <div className="legal-nav-row">
          <nav
            ref={containerRef}
            className={`legal-tabs${pill.measured ? ' has-pill' : ''}`}
            aria-label="Secciones legales y de transparencia"
          >
            <span
              aria-hidden="true"
              className={`legal-active-pill${pill.visible ? ' is-visible' : ''}${pill.animate ? ' is-animated' : ''}`}
              style={{
                transform: `translate3d(${pill.left}px, -50%, 0)`,
                width: `${pill.width}px`
              }}
            />
            {LEGAL_TABS.map((tab) => (
              <Link
                key={tab.key}
                ref={registerItem(tab.key)}
                to={tab.to}
                className={`legal-tab${active === tab.key ? ' active' : ''}`}
              >
                <LegalTabIcon tab={tab.key} />
                <span>{tab.label}</span>
              </Link>
            ))}
          </nav>
          <Link to="/" className="btn btn-secondary legal-back-btn">
            <ArrowLeft size={15} aria-hidden="true" />
            <span>Volver al mapa</span>
          </Link>
        </div>
      </div>

      <div key={active} className={bodyClass}>
        {active === 'privacy' ? (
          <PrivacyContent />
        ) : active === 'terms' ? (
          <TermsContent />
        ) : (
          <TransparencyContent />
        )}
      </div>
    </main>
  );
}

export function LegalSection() {
  const { pathname } = useLocation();
  return <LegalSectionView active={tabKeyForPath(pathname)} />;
}

export function PrivacyPage() {
  return <LegalSectionView active="privacy" />;
}

export function TermsPage() {
  return <LegalSectionView active="terms" />;
}

export function TransparencyPage() {
  return <LegalSectionView active="transparency" />;
}
