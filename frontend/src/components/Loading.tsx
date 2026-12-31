export function Spinner() {
  return <span className="spinner" aria-hidden="true" />;
}

export function SkeletonBlock({
  height = 16,
  width = '100%'
}: {
  height?: number | string;
  width?: number | string;
}) {
  return <span className="skeleton" style={{ height, width }} aria-hidden="true" />;
}

export function SkeletonRows({ count = 4 }: { count?: number }) {
  return (
    <div className="stack-list" role="status" aria-busy="true" aria-label="Cargando">
      {Array.from({ length: count }).map((_, idx) => (
        <div className="item-row" key={idx}>
          <div style={{ width: '65%' }}>
            <SkeletonBlock height={14} width="55%" />
            <SkeletonBlock height={12} width="85%" />
          </div>
          <SkeletonBlock height={14} width={72} />
        </div>
      ))}
    </div>
  );
}
