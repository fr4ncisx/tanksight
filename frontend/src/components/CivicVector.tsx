export function WaterTowerLegendIcon() {
  return (
    <svg
      className="legend-tank-icon"
      viewBox="0 0 44 54"
      width="20"
      height="24"
      fill="none"
      aria-hidden="true"
    >
      <path
        d="M22 50 C22 50 38 35.5 38 21.5 C38 12.4 30.8 5 22 5 C13.2 5 6 12.4 6 21.5 C6 35.5 22 50 22 50 Z"
        fill="var(--brand-primary)"
        stroke="var(--surface-card)"
        strokeWidth="2.5"
        strokeLinejoin="round"
      />
      <circle cx="22" cy="21" r="12.5" fill="var(--surface-card)" />
      <rect x="14.5" y="12.5" width="15" height="7.5" rx="1.5" fill="var(--brand-primary)" />
      <path d="M13.5 12.5 Q22 8.2 30.5 12.5 Z" fill="var(--brand-primary)" />
      <path
        d="M16.5 20 L14.5 29.5 M27.5 20 L29.5 29.5 M16 24.5 L28 24.5 M15.5 27.5 L28.5 21.5 M28.5 27.5 L15.5 21.5"
        stroke="var(--brand-primary)"
        strokeWidth="1.6"
        strokeLinecap="round"
      />
    </svg>
  );
}

export function CisternLegendIcon() {
  return (
    <svg
      className="legend-cistern-icon"
      viewBox="0 0 44 54"
      width="20"
      height="24"
      fill="none"
      aria-hidden="true"
    >
      <path
        d="M22 50 C22 50 38 35.5 38 21.5 C38 12.4 30.8 5 22 5 C13.2 5 6 12.4 6 21.5 C6 35.5 22 50 22 50 Z"
        fill="var(--brand-primary)"
        stroke="var(--surface-card)"
        strokeWidth="2.5"
        strokeLinejoin="round"
      />
      <circle cx="22" cy="21" r="12.5" fill="var(--surface-card)" />
      <ellipse cx="22" cy="16" rx="9" ry="2.6" fill="var(--brand-primary)" />
      <path
        d="M13 16 V25.5 C13 27 17 28.2 22 28.2 C27 28.2 31 27 31 25.5 V16"
        fill="var(--brand-primary)"
        fillOpacity="0.22"
        stroke="var(--brand-primary)"
        strokeWidth="1.7"
      />
      <path
        d="M14.5 22 Q18.2 20 22 22 T29.5 22"
        stroke="var(--brand-primary)"
        strokeWidth="1.7"
        strokeLinecap="round"
      />
    </svg>
  );
}

export function EmptyStateVector({
  kind
}: {
  kind: 'alerts' | 'complaints' | 'crew' | 'cuts';
}) {
  return (
    <svg
      className="empty-vector"
      viewBox="0 0 88 64"
      fill="none"
      aria-hidden="true"
    >
      <rect x="10" y="10" width="68" height="44" rx="8" fill="var(--surface-card)" stroke="var(--border-strong)" strokeWidth="1.5" />
      {kind === 'alerts' && (
        <>
          <circle cx="44" cy="32" r="13" fill="var(--status-normal-bg)" stroke="var(--status-normal)" strokeWidth="1.5" />
          <path d="M38.5 32.5L42 36L49.5 28" stroke="var(--status-normal)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
        </>
      )}
      {kind === 'cuts' && (
        <>
          <rect x="28" y="20" width="32" height="24" rx="4" fill="var(--status-cut-bg)" stroke="var(--status-cut)" strokeWidth="1.5" />
          <line x1="28" y1="28" x2="60" y2="28" stroke="var(--status-cut)" strokeWidth="1.5" />
          <line x1="36" y1="17" x2="36" y2="23" stroke="var(--status-cut)" strokeWidth="1.5" strokeLinecap="round" />
          <line x1="52" y1="17" x2="52" y2="23" stroke="var(--status-cut)" strokeWidth="1.5" strokeLinecap="round" />
        </>
      )}
      {kind === 'complaints' && (
        <>
          <rect x="26" y="21" width="36" height="22" rx="4" fill="var(--brand-surface)" stroke="var(--brand-primary)" strokeWidth="1.5" />
          <line x1="33" y1="29" x2="55" y2="29" stroke="var(--brand-primary)" strokeWidth="1.5" strokeLinecap="round" />
          <line x1="33" y1="36" x2="47" y2="36" stroke="var(--brand-primary)" strokeWidth="1.5" strokeLinecap="round" />
        </>
      )}
      {kind === 'crew' && (
        <>
          <circle cx="44" cy="32" r="12" fill="var(--brand-surface)" stroke="var(--brand-primary)" strokeWidth="1.5" />
          <path d="M39 32H49M44 27V37" stroke="var(--brand-primary)" strokeWidth="1.8" strokeLinecap="round" />
        </>
      )}
    </svg>
  );
}
