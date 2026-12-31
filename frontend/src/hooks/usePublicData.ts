import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { apiFetch } from '../api/client';
import { isRetryableError } from '../api/errors';
import type { PagedResponse } from '../types/common';
import type { PublicOverview, ScheduledCut } from '../types/network';
import type { OperatorFlowMetrics } from '../types/telemetry';

const RETRY_DELAYS_MS = [1_000, 3_000];

function shouldRetryPublicQuery(failureCount: number, error: unknown): boolean {
  return isRetryableError(error) && failureCount < RETRY_DELAYS_MS.length;
}

function publicRetryDelay(attemptIndex: number): number {
  return RETRY_DELAYS_MS[Math.min(attemptIndex, RETRY_DELAYS_MS.length - 1)];
}

export function usePublicOverviewLive() {
  const [liveOverview, setLiveOverview] = useState<PublicOverview | null>(null);

  const overviewQuery = useQuery({
    queryKey: ['public-overview'],
    queryFn: () => apiFetch<PublicOverview>('/api/v1/public/overview'),
    retry: shouldRetryPublicQuery,
    retryDelay: publicRetryDelay
  });

  useEffect(() => {
    const source = new EventSource('/api/v1/public/stream');
    source.addEventListener('public-summary', (event) => {
      try {
        const parsed = JSON.parse((event as MessageEvent<string>).data) as PublicOverview;
        setLiveOverview(parsed);
      } catch {
        return;
      }
    });
    return () => {
      source.close();
    };
  }, []);

  const retryAll = () => {
    void overviewQuery.refetch();
  };

  return {
    overview: liveOverview ?? overviewQuery.data ?? null,
    overviewQuery,
    retryAll
  };
}

export function useOperatorFlow(range: '24h' | '7d' | '30d', enabled: boolean) {
  return useQuery({
    queryKey: ['operator-flow', range],
    enabled,
    queryFn: () => apiFetch<OperatorFlowMetrics>(`/api/v1/operator/metrics/flow?range=${range}`),
    retry: shouldRetryPublicQuery,
    retryDelay: publicRetryDelay
  });
}

export function usePublicCuts() {
  return useQuery({
    queryKey: ['public-cuts'],
    queryFn: () => apiFetch<PagedResponse<ScheduledCut>>('/api/v1/public/scheduled-cuts?size=20'),
    retry: shouldRetryPublicQuery,
    retryDelay: publicRetryDelay
  });
}
