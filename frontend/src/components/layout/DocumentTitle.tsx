import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { pageMetaForPath } from '../../utils/pageMeta';

function upsertMeta(attribute: 'name' | 'property', key: string, content: string) {
  let meta = document.head.querySelector<HTMLMetaElement>(`meta[${attribute}="${key}"]`);
  if (!meta) {
    meta = document.createElement('meta');
    meta.setAttribute(attribute, key);
    document.head.append(meta);
  }
  meta.setAttribute('content', content);
}

export function DocumentTitle() {
  const { pathname } = useLocation();

  useEffect(() => {
    const pageMeta = pageMetaForPath(pathname);
    document.title = pageMeta.title;
    upsertMeta('name', 'description', pageMeta.description);
    upsertMeta('name', 'robots', pageMeta.indexable ? 'index, follow' : 'noindex, nofollow');
    upsertMeta('property', 'og:title', pageMeta.title);
    upsertMeta('property', 'og:description', pageMeta.description);
    upsertMeta('name', 'twitter:title', pageMeta.title);
    upsertMeta('name', 'twitter:description', pageMeta.description);
    const canonicalUrl = `${window.location.origin}${pageMeta.canonicalPath}`;
    upsertMeta('property', 'og:url', canonicalUrl);
    let canonical = document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
    if (!canonical) {
      canonical = document.createElement('link');
      canonical.setAttribute('rel', 'canonical');
      document.head.append(canonical);
    }
    canonical.setAttribute('href', canonicalUrl);
  }, [pathname]);

  return null;
}
