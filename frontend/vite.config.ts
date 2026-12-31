import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

const publicRoutes = ['/', '/cuts', '/flows', '/privacy', '/terms', '/transparency'];

const privateRoutes = ['/access', '/login', '/accounts', '/register', '/citizen', '/operator', '/crew', '/admin'];

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const siteUrl = (env.VITE_SITE_URL || process.env.VITE_SITE_URL || 'https://tanksight.localhost').replace(/\/+$/, '');
  const robots = [
    'User-agent: *',
    'Allow: /',
    ...privateRoutes.map((route) => `Disallow: ${route}`),
    '',
    `Sitemap: ${siteUrl}/sitemap.xml`,
    ''
  ].join('\n');
  const sitemap = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
    ...publicRoutes.map((route) => `  <url><loc>${siteUrl}${route}</loc></url>`),
    '</urlset>',
    ''
  ].join('\n');

  return {
    plugins: [
      tailwindcss(),
      react(),
      {
        name: 'seo-files',
        transformIndexHtml: (html) => html.replaceAll('__SITE_URL__', siteUrl),
        generateBundle() {
          this.emitFile({ type: 'asset', fileName: 'robots.txt', source: robots });
          this.emitFile({ type: 'asset', fileName: 'sitemap.xml', source: sitemap });
        }
      }
    ],
    build: {
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (!id.includes('node_modules')) {
              return undefined;
            }
            if (id.includes('/recharts/') || id.includes('/victory-vendor/') || id.includes('/d3-')) {
              return 'charts';
            }
            if (id.includes('/leaflet/')) {
              return 'maps';
            }
            if (id.includes('/@tanstack/')) {
              return 'query';
            }
            if (id.includes('/lucide-react/')) {
              return 'icons';
            }
            if (
              id.includes('/react/') ||
              id.includes('/react-dom/') ||
              id.includes('/react-router') ||
              id.includes('/scheduler/')
            ) {
              return 'react-vendor';
            }
            return undefined;
          }
        }
      }
    }
  };
});
