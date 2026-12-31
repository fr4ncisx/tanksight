import { describe, expect, it } from 'bun:test';
import { navKeyForPath, navOrderForPath } from '../../src/utils/navOrder';

describe('navOrder helpers', () => {
  it('maps primary and operations routes to ordered nav keys', () => {
    expect(navKeyForPath('/')).toBe('map');
    expect(navKeyForPath('/tanks/')).toBe('map');
    expect(navKeyForPath('/cuts')).toBe('cuts');
    expect(navKeyForPath('/flows')).toBe('flow');
    expect(navKeyForPath('/flow')).toBe('flow');
    expect(navKeyForPath('/help')).toBe('help');
    expect(navKeyForPath('/operator')).toBe('operations');
    expect(navKeyForPath('/crew/123')).toBe('operations');
    expect(navKeyForPath('/admin')).toBe('operations');

    expect(navOrderForPath('/')).toBe(0);
    expect(navOrderForPath('/cuts')).toBe(1);
    expect(navOrderForPath('/flows')).toBe(2);
    expect(navOrderForPath('/help')).toBe(3);
    expect(navOrderForPath('/admin')).toBe(4);
  });

  it('returns null for routes outside the main navbar', () => {
    expect(navKeyForPath('/access')).toBeNull();
    expect(navKeyForPath('/accounts')).toBeNull();
    expect(navKeyForPath('/privacy')).toBeNull();
    expect(navKeyForPath('/citizen')).toBeNull();
    expect(navOrderForPath('/unknown')).toBeNull();
  });
});
