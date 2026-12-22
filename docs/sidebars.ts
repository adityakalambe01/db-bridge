import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    {type: 'category', label: 'Introduction', items: ['intro/introduction','intro/what-is-db-bridge','intro/features','intro/use-cases','intro/supported-databases','intro/limitations']},
    {type: 'category', label: 'Getting Started', items: ['getting-started/prerequisites','getting-started/installation','getting-started/docker-installation','getting-started/local-development','getting-started/configuration','getting-started/first-migration']},
    {type: 'category', label: 'Architecture', items: ['architecture/overview','architecture/system-architecture','architecture/frontend-architecture','architecture/backend-architecture','architecture/migration-engine','architecture/connector-architecture','architecture/schema-representation','architecture/data-flow']},
    {type: 'category', label: 'Databases', items: ['databases/overview','databases/connector-roadmap','databases/sql-coverage','databases/sql-phase2-providers','databases/sql-phase3-providers','databases/sql-phase4-5-providers','databases/nosql-coverage','databases/nosql-phase2-providers','databases/nosql-phase3-5-providers','databases/nosql-phase6-7-and-vector','databases/postgresql','databases/mysql','databases/mariadb','databases/sqlserver','databases/sqlite','databases/mongodb','databases/additional-connectors']},
    {type: 'category', label: 'Migrations', items: ['migrations/overview','migrations/sql-to-sql','migrations/sql-to-nosql','migrations/nosql-to-sql','migrations/nosql-to-nosql','migrations/schema-mapping','migrations/type-conversion','migrations/relationship-mapping','migrations/data-transformation','migrations/batch-processing','migrations/validation','migrations/recovery','migration-phases-guide','mongo-to-redis-semantics']},
    {type: 'category', label: 'API', items: ['api/overview','api/authentication','api/connections','api/schemas','api/migrations','api/jobs','api/reports','api/errors']},
    {type: 'category', label: 'CLI', items: ['cli/overview','cli/installation','cli/commands','cli/examples']},
    {type: 'category', label: 'Security', items: ['security/overview','security/threat-model','security/credential-management','security/encryption','security/network-security','security/best-practices']},
    {type: 'category', label: 'Deployment', items: ['deployment/overview','deployment/docker-compose','deployment/production-deployment','deployment/operations-runbook','deployment/environment-variables','deployment/volumes-and-storage','deployment/backups','deployment/upgrades']},
    {type: 'category', label: 'Development', items: ['development/setup','development/project-structure','development/coding-standards','development/testing','development/adding-connectors','development/extending-engine','development/contributing']},
    {type: 'category', label: 'Troubleshooting', items: ['troubleshooting/common-errors','troubleshooting/connection-errors','troubleshooting/migration-errors','troubleshooting/docker-errors']},
    {type: 'category', label: 'Reference', items: ['reference/glossary','reference/terminology','reference/compatibility','reference/release-checklist','reference/release-notes','reference/license']},
  ],
};

export default sidebars;
