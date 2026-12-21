window.PREVIEW_PAGES = window.PREVIEW_PAGES || {};

window.PREVIEW_PAGES.overview = function () {
  const { connections, jobs, events } = window.PREVIEW_DATA;
  const active = jobs.filter((j) => j.status === "RUNNING").length;
  const completed = jobs.filter((j) => j.status.startsWith("COMPLETED")).length;
  const failed = jobs.filter((j) => j.status === "FAILED").length;
  const cancelled = jobs.filter((j) => j.status === "CANCELLED").length;
  const succeededRec = jobs.reduce((s, j) => s + j.succeeded, 0);
  const skippedRec = jobs.reduce((s, j) => s + j.skipped, 0);
  const failedRec = jobs.reduce((s, j) => s + j.failed, 0);

  const statusChart = window.PREVIEW_CHARTS.barChart([
    { label: "Active", count: active, color: "#3b82f6" },
    { label: "Completed", count: completed, color: "#10b981" },
    { label: "Failed", count: failed, color: "#ef4444" },
    { label: "Cancelled", count: cancelled, color: "#94a3b8" },
  ]);

  const donutChart = window.PREVIEW_CHARTS.donutChart(
    [
      { label: "Succeeded", count: succeededRec, color: "#10b981" },
      { label: "Skipped", count: skippedRec, color: "#f59e0b" },
      { label: "Failed", count: failedRec, color: "#ef4444" },
    ],
    "records",
    (succeededRec + skippedRec + failedRec).toLocaleString()
  );

  const timelineHtml = events
    .map(
      (e) => `
      <div class="timeline-item">
        <span class="timeline-dot" style="background:var(--${e.tone === "blue" ? "accent-hover" : e.tone})"></span>
        <div class="w-full">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <span class="text-sm text-secondary">${e.text}</span>
            <span class="badge badge-${e.tone}">${e.tag}</span>
          </div>
          <p class="text-xs text-faint mt-1 mono">${e.time}</p>
        </div>
      </div>`
    )
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Overview</h1>
        <p class="page-subtitle">Database migration control center across SQL &amp; NoSQL workflows</p>
      </div>
      <div class="flex gap-2">
        <button class="btn btn-outline" data-nav="connections">${icon("database", 15)} Add connection</button>
        <button class="btn btn-primary" data-nav="migrations">${icon("plus", 15)} New migration</button>
      </div>
    </div>

    <div class="grid grid-4">
      <div class="card"><div class="card-body-compact">
        <div class="flex items-center justify-between text-muted text-sm"><span>Connections</span>${icon("database", 16)}</div>
        <p class="kpi-value mt-2">${connections.length}</p>
        <p class="text-xs text-faint mt-1">3 verified · 1 planned preview</p>
      </div></div>
      <div class="card"><div class="card-body-compact">
        <div class="flex items-center justify-between text-muted text-sm"><span>Active migrations</span>${icon("swap", 16)}</div>
        <p class="kpi-value mt-2">${active}</p>
        <p class="text-xs text-accent mt-1">job-1042 running at 3,420 rows/s</p>
      </div></div>
      <div class="card"><div class="card-body-compact">
        <div class="flex items-center justify-between text-muted text-sm"><span>Completed</span>${icon("check", 16)}</div>
        <p class="kpi-value mt-2">${completed}</p>
        <p class="text-xs text-green mt-1">1 clean · 1 with warnings</p>
      </div></div>
      <div class="card"><div class="card-body-compact">
        <div class="flex items-center justify-between text-muted text-sm"><span>Failed</span>${icon("alert", 16)}</div>
        <p class="kpi-value mt-2">${failed}</p>
        <p class="text-xs text-red mt-1">Constraint conflict in job-1039</p>
      </div></div>
    </div>

    <div class="grid grid-2 mt-4">
      <div class="card">
        <div class="card-header"><div>
          <h2 class="card-title">Jobs by status</h2>
          <p class="card-desc">Aggregated from persisted internal PostgreSQL metadata</p>
        </div></div>
        <div class="card-body">${statusChart}</div>
      </div>
      <div class="card">
        <div class="card-header"><div>
          <h2 class="card-title">Record outcomes</h2>
          <p class="card-desc">Succeeded, skipped, and failed counts across recent runs</p>
        </div></div>
        <div class="card-body">${donutChart}</div>
      </div>
    </div>

    <div class="grid grid-2 mt-4">
      <div class="card">
        <div class="card-header">
          <div><h2 class="card-title">Recent activity timeline</h2><p class="card-desc">Redacted lifecycle &amp; validation events (no row values)</p></div>
          <button class="btn btn-sm btn-outline" data-nav="history">View all</button>
        </div>
        <div class="card-body"><div class="timeline">${timelineHtml}</div></div>
      </div>
      <div class="card">
        <div class="card-header"><div>
          <h2 class="card-title">Workspace modules</h2>
          <p class="card-desc">Jump into any completed workflow area</p>
        </div></div>
        <div class="card-body stack-sm">
          ${[
            ["connections", "Connections", "Structured & URI profiles, secret masking, independent source/target tests."],
            ["schema", "Schema Explorer", "Browse versioned schema snapshots, indexes, FKs, and sampling confidence."],
            ["migrations", "Migration Wizard", "8-step guided flow with capability filtering, DDL preview, and live progress."],
            ["reports", "Validation Reports", "Row counts, checksums, warning summaries, and JSON/CSV export."],
          ].map(([id, title, desc]) => `
            <button class="card card-hover" data-nav="${id}" style="padding:12px 14px;text-align:left;cursor:pointer;width:100%">
              <div class="flex items-center justify-between">
                <strong class="text-sm">${title}</strong>
                <span class="text-accent">${icon("arrowRight", 15)}</span>
              </div>
              <p class="text-xs text-muted mt-1">${desc}</p>
            </button>`).join("")}
        </div>
      </div>
    </div>`;
};

window.PREVIEW_PAGES.connections = function (state) {
  const mode = state.connMode || "structured";
  const rows = window.PREVIEW_DATA.connections
    .map(
      (c) => `
      <tr>
        <td>
          <div class="font-medium" style="color:var(--text-primary)">${c.name}</div>
          <div class="text-xs text-faint mono">${c.host} / ${c.database}</div>
        </td>
        <td><span class="badge ${c.family === "SQL" ? "badge-blue" : "badge-purple"}">${c.providerLabel}</span></td>
        <td><span class="text-xs mono">${c.tls}</span></td>
        <td><span class="text-xs text-faint mono">${c.secretRef}</span></td>
        <td><span class="badge ${c.status === "Verified" ? "badge-green" : "badge-amber"}">${c.status}</span><div class="text-xs text-faint mt-1">${c.lastTest}</div></td>
        <td>
          <div class="flex gap-1 flex-wrap">
            <button class="btn btn-sm btn-outline" data-toast="Test succeeded: ${c.name} (${c.lastTest})">Test</button>
            <button class="btn btn-sm btn-outline" data-nav="schema">Discover</button>
          </div>
        </td>
      </tr>`
    )
    .join("");

  const formFields = mode === "uri"
    ? `
      <div class="field"><label class="field-label">Connection URI (credentials redacted on save &amp; logs)</label>
        <input class="input mono" placeholder="postgresql://user:***@pg-orders.internal:5432/orders_db?sslmode=verify-full" />
      </div>
      <div class="alert alert-info mt-2">${icon("lock", 15)}<div>Raw secret-bearing URIs are parsed, normalized, and never echoed back in API responses, logs, or UI reads.</div></div>`
    : `
      <div class="grid grid-3">
        <div class="field"><label class="field-label">Display name</label><input class="input" value="analytics-replica-pg" /></div>
        <div class="field"><label class="field-label">Database provider</label>
          <select class="select"><option>PostgreSQL</option><option>MySQL</option><option>SQLite</option><option>MongoDB</option><option>MariaDB</option><option>SQL Server</option></select>
        </div>
        <div class="field"><label class="field-label">SSL / TLS mode</label>
          <select class="select"><option>verify-full</option><option>verify-ca</option><option>require</option><option>prefer</option><option>disable</option></select>
        </div>
        <div class="field"><label class="field-label">Host</label><input class="input mono" value="pg-replica.internal" /></div>
        <div class="field"><label class="field-label">Port</label><input class="input mono" value="5432" /></div>
        <div class="field"><label class="field-label">Database / Catalog</label><input class="input mono" value="orders_analytics" /></div>
        <div class="field"><label class="field-label">Username</label><input class="input" value="dbbridge_rw" /></div>
        <div class="field"><label class="field-label">Password (write-only)</label><input class="input" type="password" value="••••••••••••" /></div>
        <div class="field"><label class="field-label">Timeout (seconds)</label><input class="input mono" value="10" /></div>
      </div>`;

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Connections</h1>
        <p class="page-subtitle">Manage source &amp; target profiles independently from DB Bridge's internal metadata PostgreSQL</p>
      </div>
      <div class="tabs">
        <button class="tab-btn ${mode === "structured" ? "active" : ""}" data-set-state="connMode:structured">Structured fields</button>
        <button class="tab-btn ${mode === "uri" ? "active" : ""}" data-set-state="connMode:uri">Connection URI</button>
      </div>
    </div>

    <div class="card mb-4">
      <div class="card-header"><div>
        <h2 class="card-title">Create or update connection profile</h2>
        <p class="card-desc">Provider-specific validation, SSRF destination checks, and write-only secret handling</p>
      </div></div>
      <div class="card-body">
        ${formFields}
        <div class="flex flex-wrap gap-2 mt-4">
          <button class="btn btn-primary" data-toast="Preview: connection profile validated and saved with encrypted secret reference.">${icon("plus", 15)} Save profile</button>
          <button class="btn btn-outline" data-toast="Preview: host resolution &amp; TLS handshake passed (21ms).">${icon("refresh", 15)} Test connectivity</button>
        </div>
      </div>
    </div>

    <div class="card mb-4">
      <div class="card-header"><div>
        <h2 class="card-title">Independent source / target pre-flight test</h2>
        <p class="card-desc">Verify both endpoints separately before starting discovery or migration</p>
      </div></div>
      <div class="card-body flex flex-wrap items-center gap-3">
        <select class="select" style="max-width:260px">${window.PREVIEW_DATA.connections.map((c) => `<option>${c.name} (${c.providerLabel})</option>`).join("")}</select>
        <span class="text-faint">${icon("arrowRight", 16)}</span>
        <select class="select" style="max-width:260px">${window.PREVIEW_DATA.connections.slice(1).concat(window.PREVIEW_DATA.connections[0]).map((c) => `<option>${c.name} (${c.providerLabel})</option>`).join("")}</select>
        <button class="btn btn-secondary" data-toast="Source reachable (18ms) · Target reachable (24ms) · Credentials redacted.">Test both endpoints</button>
      </div>
    </div>

    <div class="card">
      <div class="card-header"><div>
        <h2 class="card-title">Saved profiles (${window.PREVIEW_DATA.connections.length})</h2>
        <p class="card-desc">Server-reported status and masked secret references</p>
      </div></div>
      <div class="table-wrap">
        <table class="data-table">
          <thead><tr><th>Profile</th><th>Provider</th><th>TLS</th><th>Secret Ref</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
    </div>`;
};
