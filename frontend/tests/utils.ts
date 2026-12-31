import { spyOn } from 'bun:test';

type FetchImpl = (url: string, init?: RequestInit) => Promise<Response>;

export function stubFetch(impl: FetchImpl) {
  const spy = spyOn(globalThis, 'fetch');
  spy.mockImplementation(impl as unknown as typeof fetch);
  return spy;
}
