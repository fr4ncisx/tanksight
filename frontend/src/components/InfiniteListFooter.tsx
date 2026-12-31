import { Spinner } from './Loading';

interface InfiniteListFooterProps {
  hasNextPage: boolean;
  isFetchingNextPage: boolean;
  onLoadMore: () => void;
  loadingLabel: string;
  loadMoreLabel: string;
  endLabel: string;
}

export function InfiniteListFooter({
  hasNextPage,
  isFetchingNextPage,
  onLoadMore,
  loadingLabel,
  loadMoreLabel,
  endLabel
}: InfiniteListFooterProps) {
  return (
    <div className="infinite-sentinel">
      {isFetchingNextPage ? (
        <div className="infinite-loading" role="status">
          <Spinner />
          <span>{loadingLabel}</span>
        </div>
      ) : hasNextPage ? (
        <button type="button" className="btn btn-secondary" onClick={onLoadMore}>
          {loadMoreLabel}
        </button>
      ) : (
        <span className="muted">{endLabel}</span>
      )}
    </div>
  );
}
