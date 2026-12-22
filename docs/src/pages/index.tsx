import type {ReactNode} from 'react';
import Link from '@docusaurus/Link';
import Layout from '@theme/Layout';
import Heading from '@theme/Heading';

export default function Home(): ReactNode {
  return (
    <Layout title="Database migration platform" description="Documentation for InnoDareDevil DB Bridge">
      <header className="hero hero--primary">
        <div className="container">
          <Heading as="h1" className="hero__title">InnoDareDevil DB Bridge</Heading>
          <p className="hero__subtitle">Connect. Transform. Migrate. Validate.</p>
          <div style={{display: 'flex', gap: '0.75rem', flexWrap: 'wrap'}}>
            <Link className="button button--secondary button--lg" to="/docs/quick-start">
              Quick start
            </Link>
            <Link className="button button--outline button--lg" style={{color: '#fff', borderColor: '#fff'}} to="/docs/architecture/overview">
              Architecture
            </Link>
          </div>
        </div>
      </header>
      <main className="container margin-vert--xl">
        <div className="row">
          <div className="col col--4">
            <h3>Web, CLI & Desktop</h3>
            <p>Run migrations from the Next.js dashboard, the <code>dbbridge</code> CLI, or the hardened Electron desktop shell.</p>
            <Link to="/docs/web-dashboard">Explore guides</Link>
          </div>
          <div className="col col--4">
            <h3>SQL & NoSQL Ready</h3>
            <p>Move data across PostgreSQL, MySQL, MariaDB, SQLite, H2, MongoDB, Redis, and extended connector profiles.</p>
            <Link to="/docs/databases">See supported databases</Link>
          </div>
          <div className="col col--4">
            <h3>Secure & Self-Hostable</h3>
            <p>Apache License 2.0 with AES-256-GCM credential encryption, HTTPS enforcement, rate limiting, and hardened Docker Compose.</p>
            <Link to="/docs/security">Security overview</Link>
          </div>
        </div>
        <section className="margin-top--lg">
          <h2>Run locally in 2 commands</h2>
          <pre><code>{`cp .env.example .env\ndocker compose up --build -d`}</code></pre>
          <p>
            Web Dashboard: <code>http://localhost:3000</code> · API: <code>http://localhost:8080</code> ·{' '}
            <Link to="/docs/configuration">Full `.env` guide</Link> ·{' '}
            <Link to="/docs/troubleshooting">Troubleshooting</Link>
          </p>
        </section>
      </main>
    </Layout>
  );
}
