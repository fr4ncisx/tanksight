import { SkeletonBlock, SkeletonRows } from '../Loading';

export function CitizenDashboardSkeleton() {
  return (
    <main
      id="main-content"
      tabIndex={-1}
      className="page-shell"
      role="status"
      aria-label="Cargando tu cuenta"
    >
      <section className="status-strip">
        <div className="status-strip-title" style={{ gap: 8 }}>
          <SkeletonBlock height={28} width={220} />
          <SkeletonBlock height={16} width={300} />
        </div>
        <SkeletonBlock height={22} width={160} />
      </section>
      <section className="kpi-grid">
        {[0, 1, 2, 3].map((i) => (
          <article className="card" key={i}>
            <SkeletonBlock height={12} width="55%" />
            <SkeletonBlock height={28} width="45%" />
            <SkeletonBlock height={12} width="70%" />
          </article>
        ))}
      </section>
      <section className="citizen-dashboard-grid">
        <article className="card sticky-form-card">
          <SkeletonBlock height={20} width="50%" />
          <SkeletonBlock height={14} width="90%" />
          <SkeletonBlock height={40} width="100%" />
          <SkeletonBlock height={92} width="100%" />
          <SkeletonBlock height={38} width={140} />
        </article>
        <article className="card">
          <SkeletonBlock height={20} width="40%" />
          <SkeletonRows count={5} />
        </article>
      </section>
    </main>
  );
}
