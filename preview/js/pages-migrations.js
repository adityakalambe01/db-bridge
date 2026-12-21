window.PREVIEW_PAGES = window.PREVIEW_PAGES || {};

window.PREVIEW_PAGES.migrations = function (state) {
  const step = Number(state.wizardStep || 1);
  const steps = [
    [1, "Select"],
    [2, "Discover"],
    [3, "Map"],
    [4, "Preview"],
    [5, "Warnings"],
    [6, "Execute"],
    [7, "Validate"],
    [8, "Report"],
  ];

  const stepperHtml = steps
    .map(([num, label]) => {
      const cls = num === step ? "active" : num < step ? "done" : "";
      return `<button class="step-btn ${cls}" data-set-state="wizardStep:${num}"><span class="step-num">Step ${num}</span><span class="font-medium">${label}</span></button>`;
    })
    .join("");

  const bodies = {
    1: `
      <div class="grid grid-2">
        <div class="field"><label class="field-label">Source connection</label>
          <select class="select"><option>prod-orders-postgres (PostgreSQL 17)</option><option>branch-sync-sqlite (SQLite 3.47)</option></select>
        </div>
        <div class="field"><label class="field-label">Target connection</label>
          <select class="select"><option>analytics-mysql-replica (MySQL 8.4)</option><option>catalog-mongo-cluster (MongoDB 8.0)</option></select>
        </div>
      </div>
      <div class="alert alert-green mt-4">${icon("check", 16)}<div><strong>Pair compatibility: Supported with restrictions.</strong> PostgreSQL → MySQL is evaluated from declared connector capabilities. Unsupported pairs (e.g. Redis → Vector) are blocked automatically.</div></div>
      <div class="grid grid-3 mt-4">
        <div class="field"><label class="field-label">Migration name</label><input class="input" value="Postgres orders → MySQL analytics" /></div>
        <div class="field"><label class="field-label">Batch size</label><input class="input mono" value="1000" /></div>
        <div class="field"><label class="field-label">Mode</label><select class="select"><option>Dry-run preview first</option><option>Execute immediately</option></select></div>
      </div>`,
    2: `
      <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
        <div><strong>Schema snapshot captured:</strong> <span class="mono text-accent">snap-pg-014</span> · 12 tables · 4 foreign keys · 9 indexes</div>
        <span class="badge badge-green">100% Catalog Confidence</span>
      </div>
      <div class="table-wrap"><table class="data-table">
        <thead><tr><th>Include</th><th>Source Entity</th><th>Rows (est.)</th><th>PK / FK</th><th>Target Name</th></tr></thead>
        <tbody>
          <tr><td><input type="checkbox" checked aria-label="Include customers"/></td><td class="mono">public.customers</td><td>142,800</td><td>PK: id</td><td class="mono">customers</td></tr>
          <tr><td><input type="checkbox" checked aria-label="Include orders"/></td><td class="mono">public.orders</td><td>605,000</td><td>PK: order_id · FK: customer_id</td><td class="mono">orders</td></tr>
          <tr><td><input type="checkbox" checked aria-label="Include order_items"/></td><td class="mono">public.order_items</td><td>1,482,110</td><td>PK: item_id · FK: order_id</td><td class="mono">order_items</td></tr>
        </tbody>
      </table></div>`,
    3: `
      <p class="text-sm text-muted mb-2">Type conversion &amp; non-drag keyboard-accessible mapping editor (mapping revision <span class="mono">rev 4</span>):</p>
      <div class="table-wrap"><table class="data-table">
        <thead><tr><th>Source Column</th><th>Source Type</th><th>Target Type</th><th>Compatibility</th><th>Action</th></tr></thead>
        <tbody>
          <tr><td class="mono">orders.order_id</td><td class="mono">BIGSERIAL</td><td class="mono">BIGINT AUTO_INCREMENT</td><td><span class="badge badge-green">Exact</span></td><td>Preserve sequence</td></tr>
          <tr><td class="mono">orders.total_amount</td><td class="mono">NUMERIC(12,2)</td><td class="mono">DECIMAL(12,2)</td><td><span class="badge badge-green">Exact</span></td><td>Parameterized copy</td></tr>
          <tr><td class="mono">orders.status</td><td class="mono">order_status ENUM</td><td class="mono">VARCHAR(32) + CHECK</td><td><span class="badge badge-amber">Review</span></td><td>Enum expanded</td></tr>
          <tr><td class="mono">orders.metadata</td><td class="mono">JSONB</td><td class="mono">JSON</td><td><span class="badge badge-amber">Lossy order</span></td><td>Key order not guaranteed</td></tr>
        </tbody>
      </table></div>`,
    4: `
      <p class="text-sm text-muted mb-2">Generated target DDL preview (no customer data is written in preview mode):</p>
      <div class="code-block">CREATE TABLE \`orders\` (
  \`order_id\` BIGINT NOT NULL AUTO_INCREMENT,
  \`customer_id\` CHAR(36) NOT NULL,
  \`total_amount\` DECIMAL(12,2) NOT NULL,
  \`status\` VARCHAR(32) NOT NULL,
  \`metadata\` JSON NULL,
  PRIMARY KEY (\`order_id\`),
  CONSTRAINT \`chk_orders_status\` CHECK (\`status\` IN ('pending','paid','shipped','cancelled'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;</div>`,
    5: `
      <div class="stack-sm">
        <div class="alert alert-amber">${icon("alert", 16)}<div><strong>JSONB → JSON:</strong> Binary indexing and key ordering from PostgreSQL <code>JSONB</code> are not identically preserved in MySQL <code>JSON</code>.</div></div>
        <div class="alert alert-info">${icon("info", 16)}<div><strong>Timezone semantics:</strong> <code>TIMESTAMPTZ</code> values are converted to UTC <code>DATETIME(6)</code>. Verify downstream timezone readers.</div></div>
        <label class="flex items-center gap-2 text-sm text-secondary mt-2"><input type="checkbox" checked /> I have reviewed these warnings and explicitly approve this conversion plan.</label>
      </div>`,
    6: `
      <div class="flex flex-wrap items-center justify-between gap-2 mb-2">
        <div><strong>job-1042</strong> · <span class="badge badge-blue">RUNNING</span></div>
        <div class="text-sm mono text-muted">412,800 / 605,000 rows · 3,420 rows/s · ETA 56s (smoothed)</div>
      </div>
      <div class="progress-track mb-4"><div class="progress-fill" style="width:68%"></div></div>
      <div class="stack-sm mb-4">${window.PREVIEW_CHARTS.stageBars(window.PREVIEW_DATA.jobs[0].stages)}</div>
      <div class="flex gap-2">
        <button class="btn btn-danger btn-sm" data-toast="Preview: cancellation requested safely after current batch checkpoint.">Cancel job</button>
        <button class="btn btn-outline btn-sm" data-toast="Preview: job paused cleanly; checkpoint #412 persisted.">Pause at checkpoint</button>
      </div>`,
    7: `
      <div class="grid grid-3 mb-4">
        <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Row count check</span><p class="kpi-value mt-1 text-green">605,000</p><span class="text-xs text-faint">0 missing records</span></div></div>
        <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Checksum verification</span><p class="kpi-value mt-1 text-green">99.99%</p><span class="text-xs text-faint">Sampled batches matched</span></div></div>
        <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Warnings</span><p class="kpi-value mt-1 text-amber">12</p><span class="text-xs text-faint">Truncation guard alerts</span></div></div>
      </div>
      <div class="alert alert-green">${icon("check", 16)}<div>All primary tables passed structural and row-count validation checks.</div></div>`,
    8: `
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 class="card-title">Report ready: <span class="mono">rep-1042</span></h3>
          <p class="text-sm text-muted mt-1">Elapsed: 2m 01s · Mapping rev 4 · Snapshot snap-pg-014 → snap-my-009</p>
        </div>
        <div class="flex gap-2">
          <button class="btn btn-outline" data-toast="Preview: downloaded rep-1042.json (no secrets or row values).">${icon("download", 15)} Download JSON</button>
          <button class="btn btn-primary" data-toast="Preview: downloaded rep-1042.csv summary.">${icon("download", 15)} Download CSV</button>
        </div>
      </div>`,
  };

  const activeJobs = window.PREVIEW_DATA.jobs
    .slice(0, 3)
    .map(
      (j) => `
      <tr>
        <td class="mono text-xs">${j.id}</td>
        <td><strong>${j.name}</strong><div class="text-xs text-faint">${j.direction} · ${j.mappingRev}</div></td>
        <td><span class="badge ${j.status === "RUNNING" ? "badge-blue" : j.status === "COMPLETED" ? "badge-green" : "badge-amber"}">${j.status.replaceAll("_", " ")}</span></td>
        <td style="min-width:150px"><div class="progress-track"><div class="progress-fill ${j.progress === 100 ? "green" : ""}" style="width:${j.progress}%"></div></div><div class="text-xs text-faint mt-1">${j.progress}% · ${j.elapsed}</div></td>
        <td class="mono text-xs">${j.eta}</td>
      </tr>`
    )
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Migrations</h1>
        <p class="page-subtitle">8-step guided workflow: select, discover, map, preview, warn, execute, validate &amp; report</p>
      </div>
      <div class="flex gap-2">
        <button class="btn btn-outline" data-set-state="wizardStep:${Math.max(1, step - 1)}" ${step === 1 ? "disabled" : ""}>Previous</button>
        <button class="btn btn-primary" data-set-state="wizardStep:${Math.min(8, step + 1)}" ${step === 8 ? "disabled" : ""}>Next step</button>
      </div>
    </div>

    <div class="stepper">${stepperHtml}</div>

    <div class="card mb-4">
      <div class="card-header"><div>
        <h2 class="card-title">Step ${step}: ${steps[step - 1][1]}</h2>
        <p class="card-desc">Interactive wizard preview using capability-filtered pairs</p>
      </div></div>
      <div class="card-body">${bodies[step]}</div>
    </div>

    <div class="card">
      <div class="card-header"><div><h2 class="card-title">Active &amp; recent jobs</h2><p class="card-desc">Real-time progress, elapsed duration, and smoothed ETA</p></div></div>
      <div class="table-wrap"><table class="data-table">
        <thead><tr><th>Job ID</th><th>Migration</th><th>Status</th><th>Progress</th><th>ETA</th></tr></thead>
        <tbody>${activeJobs}</tbody>
      </table></div>
    </div>`;
};
