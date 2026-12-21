import {themes as prismThemes} from 'prism-react-renderer';
import type {Config} from '@docusaurus/types';
import type * as Preset from '@docusaurus/preset-classic';

const config: Config = {
  title: 'InnoDareDevil DB Bridge',
  tagline: 'Connect. Transform. Migrate. Validate.',
  favicon: 'img/favicon.ico',
  future: {v4: true},
  url:
    process.env.DOCS_URL ??
    (process.env.VERCEL_PROJECT_PRODUCTION_URL
      ? `https://${process.env.VERCEL_PROJECT_PRODUCTION_URL}`
      : 'https://adityakalambe01.github.io'),
  baseUrl: process.env.DOCS_BASE_URL ?? (process.env.VERCEL ? '/' : '/db-bridge/'),
  organizationName: 'adityakalambe01',
  projectName: 'db-bridge',
  themes: ['@docusaurus/theme-mermaid'],
  onBrokenLinks: 'throw',
  i18n: {defaultLocale: 'en', locales: ['en']},
  presets: [
    [
      'classic',
      {
        docs: {
          sidebarPath: './sidebars.ts',
          editUrl: 'https://github.com/adityakalambe01/db-bridge/tree/main/docs/',
        },
        blog: false,
        theme: {customCss: './src/css/custom.css'},
      } satisfies Preset.Options,
    ],
  ],
  themeConfig: {
    image: 'img/logo.svg',
    colorMode: {respectPrefersColorScheme: true},
    navbar: {
      title: 'DB Bridge',
      logo: {alt: 'DB Bridge', src: 'img/logo.svg'},
      items: [
        {type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Documentation'},
        {href: 'https://github.com/adityakalambe01/db-bridge', label: 'GitHub', position: 'right'},
      ],
    },
    footer: {
      style: 'dark',
      links: [
        {title: 'Docs', items: [{label: 'Introduction', to: '/docs/intro/introduction'}, {label: 'Getting started', to: '/docs/getting-started/prerequisites'}]},
        {title: 'Community', items: [{label: 'GitHub Discussions', href: 'https://github.com/adityakalambe01/db-bridge/discussions'}, {label: 'Issue Tracker', href: 'https://github.com/adityakalambe01/db-bridge/issues'}]},
        {title: 'Project', items: [{label: 'Contributing', to: '/docs/development/contributing'}, {label: 'License', to: '/docs/reference/license'}]},
      ],
      copyright: `Copyright © ${new Date().getFullYear()} InnoDareDevil. Apache License 2.0.`,
    },
    prism: {theme: prismThemes.github, darkTheme: prismThemes.dracula},
  } satisfies Preset.ThemeConfig,
};

export default config;
