import { messages } from '../i18n/es-AR';

export interface PageMeta {
  title: string;
  description: string;
  indexable: boolean;
  canonicalPath: string;
}

const privatePaths = new Set([
  '/access',
  '/login',
  '/accounts',
  '/register',
  '/recovery',
  '/citizen',
  '/operator',
  '/crew',
  '/admin'
]);

const titlesByPath: Record<string, string> = {
  '/': messages.pageTitles.portal,
  '/tanks': messages.pageTitles.portal,
  '/cuts': messages.pageTitles.cuts,
  '/flows': messages.pageTitles.flows,
  '/flow': messages.pageTitles.flows,
  '/access': messages.pageTitles.access,
  '/login': messages.pageTitles.access,
  '/accounts': messages.pageTitles.accounts,
  '/register': messages.pageTitles.accounts,
  '/recovery': messages.pageTitles.recovery,
  '/citizen': messages.pageTitles.citizen,
  '/operator': messages.pageTitles.operator,
  '/crew': messages.pageTitles.crew,
  '/admin': messages.pageTitles.admin,
  '/privacy': messages.pageTitles.privacy,
  '/terms': messages.pageTitles.terms,
  '/transparency': messages.pageTitles.transparency,
  '/help': messages.pageTitles.help
};

const descriptionsByPath: Record<string, string> = {
  '/': messages.pageDescriptions.portal,
  '/tanks': messages.pageDescriptions.portal,
  '/cuts': messages.pageDescriptions.cuts,
  '/flows': messages.pageDescriptions.flows,
  '/flow': messages.pageDescriptions.flows,
  '/access': messages.pageDescriptions.access,
  '/login': messages.pageDescriptions.access,
  '/accounts': messages.pageDescriptions.accounts,
  '/register': messages.pageDescriptions.accounts,
  '/recovery': messages.pageDescriptions.recovery,
  '/citizen': messages.pageDescriptions.citizen,
  '/operator': messages.pageDescriptions.operator,
  '/crew': messages.pageDescriptions.crew,
  '/admin': messages.pageDescriptions.admin,
  '/privacy': messages.pageDescriptions.privacy,
  '/terms': messages.pageDescriptions.terms,
  '/transparency': messages.pageDescriptions.transparency,
  '/help': messages.pageDescriptions.help
};

const canonicalPaths: Record<string, string> = {
  '/': '/',
  '/tanks': '/',
  '/cuts': '/cuts',
  '/flows': '/flows',
  '/flow': '/flows',
  '/access': '/access',
  '/login': '/access',
  '/accounts': '/accounts',
  '/register': '/accounts',
  '/recovery': '/recovery',
  '/citizen': '/citizen',
  '/operator': '/operator',
  '/crew': '/crew',
  '/admin': '/admin',
  '/privacy': '/privacy',
  '/terms': '/terms',
  '/transparency': '/transparency',
  '/help': '/help'
};

export function pageMetaForPath(pathname: string): PageMeta {
  const normalized = pathname.length > 1 ? pathname.replace(/\/+$/, '') : pathname;
  const known = normalized in titlesByPath;
  return {
    title: titlesByPath[normalized] ?? messages.pageTitles.notFound,
    description: descriptionsByPath[normalized] ?? messages.pageDescriptions.notFound,
    indexable: known && !privatePaths.has(normalized),
    canonicalPath: canonicalPaths[normalized] ?? '/'
  };
}
