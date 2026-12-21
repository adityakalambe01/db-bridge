window.PREVIEW_PAGES = window.PREVIEW_PAGES || {};

window.PREVIEW_PAGES.history = function (state) {
  const filter = state.historyFilter || "ALL";
  const jobs = window.PREVIEW_DATA.jobs.filter((j) => {
    if (filter === "ALL") return true;
    if (filter === "COMPLETED") return j.status.startsWith("COMPLETED");
    return j.status === filter;
  });

  const rows = jobs
    .map((j) => {
      const badgeCls = j.status === "RUNNING" ? "badge-blue" : j.status === "COMPLETED" ? "badge-green" : j.status === "FAILED" ? "badge-red" : j.status === "CANCELLED" ? "badge-neutral" : "badge-amber";
      const expanded = state.expandedJob === j.id;
      return `
        <tr>
          <td class="mono text-xs">${j.id}</td>
          <td><strong>${j.name}</strong><div class="text-xs text-faint">${j.source} → ${j.target}</div></td>
          <td><span class="badge ${badgeCls}">${j.status.replaceAll("_", " ")}</span></td>
          <td class="mono text-xs">${j.processed.toLocaleString()}${j.total ? " / " + j.total.toLocaleString() : " / unknown"}</td>
          <td class="mono text-xs">${j.elapsed}</td>
          <td class="mono text-xs">${j.startedAt}</td>
          <td><button class="btn btn-sm btn-outline" data-set-state="expandedJob:${expanded ? "" : j.id}">${expanded ? "Hide" : "Details"}</button></td>
        </tr>
        ${expanded ? `
          <tr class="detail-row"><td colspan="7">
            <div class="grid grid-2" style="padding:8px 4px">
              <div class="stack-sm text-xs">
                <div><strong>Snapshots:</strong> <span class="mono">${j.snapshotPair}</span> · <strong>Mapping:</strong> ${j.mappingRev}</div>
                <div><strong>Counts:</strong> Succeeded ${j.succeeded.toLocaleString()} · Skipped ${j.skipped.toLocaleString()} · Failed ${j.failed.toLocaleString()}</div>
                <div><strong>ETA:</strong> ${j.eta} · <strong>Rate:</strong> ${j.rate}</div>
              </div>
              <div class="stack-sm">${window.PREVIEW_CHARTS.stageBars(j.stages)}</div>
            </div>
          </td></tr>` : ""}`;
    })
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Migration History</h1>
        <p class="page-subtitle">Persisted run metadata, stage timings, elapsed duration, and audit-safe event history</p>
      </div>
      <div class="tabs">
        ${[["ALL", "All"], ["RUNNING", "Running"], ["COMPLETED", "Completed"], ["FAILED", "Failed"], ["CANCELLED", "Cancelled"]]
          .map(([id, label]) => `<button class="tab-btn ${filter === id ? "active" : ""}" data-set-state="historyFilter:${id}">${label}</button>`).join("")}
      </div>
    </div>

    <div class="card">
      <div class="card-header">
        <div><h2 class="card-title">Run timeline (${jobs.length})</h2><p class="card-desc">Accessible table equivalent for status &amp; duration charts</p></div>
        <button class="btn btn-sm btn-outline" data-toast="Preview: retention policy requires explicit audited deletion.">${icon("trash", 14)} Retention policy</button>
      </div>
      <div class="table-wrap"><table class="data-table">
        <thead><tr><th>ID</th><th>Migration</th><th>Status</th><th>Processed</th><th>Elapsed</th><th>Started</th><th></th></tr></thead>
        <tbody>${rows}</tbody>
      </table></div>
    </div>`;
};

window.PREVIEW_PAGES.reports = function () {
  const cards = window.PREVIEW_DATA.reports
    .map((r) => {
      const cls = r.status === "Passed" ? "badge-green" : r.status === "Failed" ? "badge-red" : "badge-amber";
      return `
        <tr>
          <td class="mono text-xs">${r.id}</td>
          <td><strong>${r.title}</strong><div class="text-xs text-faint">Job ${r.job} · ${r.date}</div></td>
          <td><span class="badge ${cls}">${r.status}</span></td>
          <td class="mono text-xs">${r.rowsChecked}</td>
          <td class="mono text-xs">${r.mismatches}</td>
          <td class="mono text-xs">${r.warnings}</td>
          <td class="mono text-xs">${r.duration}</td>
          <td>
            <div class="flex gap-1">
              <button class="btn btn-sm btn-outline" data-toast="Preview: exported ${r.id}.json">JSON</button>
              <button class="btn btn-sm btn-outline" data-toast="Preview: exported ${r.id}.csv">CSV</button>
            </div>
          </td>
        </tr>`;
    })
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Reports</h1>
        <p class="page-subtitle">Post-migration validation outcomes, checksums, warnings, and exportable audit summaries</p>
      </div>
      <button class="btn btn-outline" data-toast="Preview: all reports validated with zero customer row data stored.">${icon("download", 15)} Export index</button>
    </div>

    <div class="grid grid-3 mb-4">
      <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Reports generated</span><p class="kpi-value mt-1">3</p><span class="text-xs text-faint">Last 24 hours</span></div></div>
      <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Records validated</span><p class="kpi-value mt-1 text-green">263,850</p><span class="text-xs text-faint">Row counts + checksums</span></div></div>
      <div class="card"><div class="card-body-compact"><span class="text-xs text-muted">Mismatches detected</span><p class="kpi-value mt-1 text-red">80</p><span class="text-xs text-faint">Isolated in job-1039</span></div></div>
    </div>

    <div class="card">
      <div class="card-header"><div><h2 class="card-title">Validation reports</h2><p class="card-desc">No passwords, URIs, or customer record payloads are included in reports</p></div></div>
      <div class="table-wrap"><table class="data-table">
        <thead><tr><th>Report</th><th>Migration</th><th>Result</th><th>Checked</th><th>Mismatches</th><th>Warnings</th><th>Duration</th><th>Export</th></tr></thead>
        <tbody>${cards}</tbody>
      </table></div>
    </div>`;
};

window.PREVIEW_PAGES.settings = function (state) {
  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Settings</h1>
        <p class="page-subtitle">Administrator credentials, security controls, retention preferences, and appearance</p>
      </div>
    </div>

    <div class="grid grid-2">
      <div class="card">
        <div class="card-header"><div><h2 class="card-title">Administrator credentials</h2><p class="card-desc">Rotate initial bootstrap credentials or inspect session status</p></div></div>
        <div class="card-body stack-sm">
          <div class="field"><label class="field-label">Current username</label><input class="input" value="admin" /></div>
          <div class="field"><label class="field-label">Current password</label><input class="input" type="password" value="••••••••••" /></div>
          <div class="field"><label class="field-label">New password</label><input class="input" type="password" placeholder="Minimum 12 characters" /></div>
          <div class="field"><label class="field-label">Confirm new password</label><input class="input" type="password" placeholder="Re-enter new password" /></div>
          <div class="flex flex-wrap gap-2 mt-2">
            <button class="btn btn-primary" data-toast="Preview: account credentials updated.">Save account changes</button>
            <button class="btn btn-outline" data-toast="Preview: local credentials cleared.">Clear local credentials</button>
          </div>
        </div>
      </div>

      <div class="stack">
        <div class="card">
          <div class="card-header"><div><h2 class="card-title">Security status</h2><p class="card-desc">Platform hardening indicators (target completed state)</p></div></div>
          <div class="card-body stack-sm text-sm">
            ${[
              ["Credential encryption", "Enabled (AES-256-GCM)", "badge-green"],
              ["SSRF destination allowlist", "Enforced", "badge-green"],
              ["Audit logging &amp; redaction", "Active", "badge-green"],
              ["Electron preload isolation", "contextIsolation: true", "badge-green"],
              ["Secret exposure in browser", "Blocked (write-only DTO)", "badge-blue"],
            ].map(([k, v, cls]) => `<div class="flex items-center justify-between"><span>${k}</span><span class="badge ${cls}">${v}</span></div>`).join("")}
          </div>
        </div>

        <div class="card">
          <div class="card-header"><div><h2 class="card-title">Appearance &amp; retention</h2><p class="card-desc">Synced with your local browser preference</p></div></div>
          <div class="card-body flex flex-wrap items-center justify-between gap-3">
            <div><strong class="text-sm">Color theme</strong><p class="text-xs text-muted">Current: ${state.theme === "light" ? "Light" : "Dark"}</p></div>
            <button class="btn btn-secondary" data-action="toggle-theme">${icon(state.theme === "light" ? "moon" : "sun", 15)} Switch theme</button>
          </div>
        </div>
      </div>
    </div>`;
};
