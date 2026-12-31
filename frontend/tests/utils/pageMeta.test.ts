import { describe, expect, it } from 'bun:test';
import { messages } from '../../src/i18n/es-AR';
import { pageMetaForPath } from '../../src/utils/pageMeta';

describe('pageMetaForPath', () => {
  it('returns indexable portal metadata for the home and tanks routes', () => {
    const meta = pageMetaForPath('/');
    expect(meta.title).toBe('TankSight — Agua potable y reclamos');
    expect(meta.description).toContain('Santo Tomé, Santa Fe');
    expect(meta.indexable).toBe(true);
    expect(pageMetaForPath('/tanks/').canonicalPath).toBe('/');
  });

  it('returns a section-specific title and description for public views', () => {
    const meta = pageMetaForPath('/cuts');
    expect(meta.title).toBe('TankSight — Cortes y alertas');
    expect(meta.description).toContain('Cortes programados');
    expect(meta.indexable).toBe(true);
    expect(pageMetaForPath('/operator/flows').indexable).toBe(false);
    expect(pageMetaForPath('/operator/flows').canonicalPath).toBe('/operator/flows');
  });

  it('keeps page titles prefixed with TankSight and free of city or province names', () => {
    for (const title of Object.values(messages.pageTitles)) {
      expect(title.startsWith('TankSight — ')).toBe(true);
      expect(title).not.toMatch(/Santo Tomé|Santa Fe/i);
    }
  });

  it('marks private views as non-indexable', () => {
    expect(pageMetaForPath('/operator').indexable).toBe(false);
    expect(pageMetaForPath('/login').canonicalPath).toBe('/access');
  });

  it('falls back to the not-found metadata for unknown routes', () => {
    const meta = pageMetaForPath('/unknown');
    expect(meta.title).toBe('TankSight — Página no encontrada');
    expect(meta.indexable).toBe(false);
    expect(meta.canonicalPath).toBe('/');
  });
});
