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
          <Link className="button button--secondary button--lg" to="/docs/getting-started/prerequisites">
            Get started
          </Link>
        </div>
      </header>
      <main className="container margin-vert--xl">
        <div className="row">
          <div className="col col--6">
            <h2>Open and self-hostable</h2>
            <p>Apache License 2.0 and independent of mandatory external infrastructure.</p>
          </div>
          <div className="col col--6">
            <h2>Current status</h2>
            <p>The foundation includes a dashboard shell, Spring Boot API, PostgreSQL configuration, Docker Compose, and health checks.</p>
          </div>
        </div>
        <div className="row margin-top--lg">
          <div className="col col--4"><h3>Architecture</h3><p>Spring Boot, Next.js, PostgreSQL, Maven, and Docker.</p></div>
          <div className="col col--4"><h3>Database coverage</h3><p>No connector is implemented yet. PostgreSQL, MySQL, SQLite, and MongoDB are planned priorities.</p></div>
          <div className="col col--4"><h3>Contribute</h3><p><a href="https://github.com/adityakalambe01/db-bridge">View the repository</a> or read the <Link to="/docs/development/contributing">contributor guide</Link>.</p></div>
        </div>
        <section className="margin-top--lg">
          <h2>Quick start</h2>
          <pre><code>{`cp .env.example .env\ndocker compose up --build`}</code></pre>
          <p>Frontend: <code>http://localhost:3000</code>. API: <code>http://localhost:8080</code>.</p>
        </section>
      </main>
    </Layout>
  );
}
