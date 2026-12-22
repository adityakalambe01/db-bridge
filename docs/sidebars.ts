import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    {
      type: 'category',
      label: 'Get Started',
      items: ['intro', 'quick-start', 'configuration', 'first-migration'],
    },
    {
      type: 'category',
      label: 'Using DB Bridge',
      items: ['web-dashboard', 'cli', 'desktop', 'migrations', 'databases'],
    },
    {
      type: 'category',
      label: 'Architecture',
      items: [
        'architecture/overview',
        'architecture/system-architecture',
        'architecture/backend-architecture',
        'architecture/frontend-architecture',
        'architecture/migration-engine',
        'architecture/connector-architecture',
        'architecture/data-flow',
      ],
    },
    {
      type: 'category',
      label: 'Operations & Reference',
      items: ['api', 'security', 'deployment', 'troubleshooting'],
    },
  ],
};

export default sidebars;
