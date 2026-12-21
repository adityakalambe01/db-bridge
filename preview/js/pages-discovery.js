window.PREVIEW_PAGES = window.PREVIEW_PAGES || {};

window.PREVIEW_PAGES.schema = function (state) {
  const entities = window.PREVIEW_DATA.entities;
  const selectedName = state.selectedEntity || entities[0].name;
  const entity = entities.find((e) => e.name === selectedName) || entities[0];

  const treeHtml = entities
    .map(
      (e) => `
      <button class="tree-item ${e.name === entity.name ? "active" : ""}" data-set-state="selectedEntity:${e.name}">
        <span class="mono text-xs">${e.name}</span>
        <span class="badge badge-outline">${e.type}</span>
      </button>`
    )
    .join("");

  const fieldRows = entity.fields
    .map(
      (f) => `
      <tr>
        <td class="mono font-medium" style="color:var(--text-primary)">${f.col}</td>
        <td class="mono text-xs text-accent">${f.type}</td>
        <td>${f.nullable}</td>
        <td>${f.key !== "—" ? `<span class="badge badge-neutral">${f.key}</span>` : "—"}</td>
        <td class="text-xs text-muted">${f.note}</td>
      </tr>`
    )
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Schema Explorer</h1>
        <p class="page-subtitle">Browse versioned discovery snapshots, constraints, indexes, and NoSQL profiling confidence</p>
      </div>
      <div class="flex gap-2 flex-wrap">
        <select class="select" style="width:220px"><option>prod-orders-postgres</option><option>catalog-mongo-cluster</option><option>analytics-mysql-replica</option></select>
        <select class="select" style="width:160px"><option>snap-pg-014 (latest)</option><option>snap-pg-013</option><option>snap-mg-003</option></select>
        <button class="btn btn-primary" data-toast="Preview: bounded metadata discovery completed (no customer rows copied).">${icon("refresh", 15)} Re-discover</button>
      </div>
    </div>

    <div class="alert alert-info mb-4">${icon("shield", 16)}<div><strong>Metadata only:</strong> Only structural schema snapshots and sampling statistics are persisted in internal PostgreSQL. Customer table/document rows are never stored here.</div></div>

    <div class="explorer-layout">
      <div class="card">
        <div class="card-header"><div><h2 class="card-title">Discovered entities</h2><p class="card-desc">Paginated catalog (page 1 of 1)</p></div></div>
        <div class="card-body stack-sm">${treeHtml}</div>
      </div>

      <div class="card">
        <div class="card-header">
          <div>
            <h2 class="card-title mono">${entity.name}</h2>
            <p class="card-desc">${entity.type} · Est. ${entity.rows} records · Confidence: <strong>${entity.confidence}</strong></p>
          </div>
          <span class="badge ${entity.warning ? "badge-amber" : "badge-green"}">${entity.warning ? "Partial profiling" : "Complete"}</span>
        </div>
        <div class="card-body stack">
          ${entity.warning ? `<div class="alert alert-amber">${icon("alert", 16)}<div>${entity.warning}</div></div>` : ""}
          <div class="table-wrap"><table class="data-table">
            <thead><tr><th>Field / Column</th><th>Type</th><th>Nullable</th><th>Key / Index</th><th>Mapping Note</th></tr></thead>
            <tbody>${fieldRows}</tbody>
          </table></div>
        </div>
      </div>
    </div>`;
};

window.PREVIEW_PAGES.connectors = function (state) {
  const filter = state.connectorFilter || "ALL";
  const list = window.PREVIEW_DATA.connectors.filter((c) => {
    if (filter === "ALL") return true;
    if (filter === "VERIFIED") return c.status === "Provider verified";
    return c.track === filter;
  });

  const cards = list
    .map((c) => {
      const badgeCls = c.status === "Provider verified" ? "badge-green" : c.status === "Planned" ? "badge-blue" : "badge-outline";
      return `
        <div class="connector-card">
          <div class="flex items-center justify-between gap-2">
            <strong class="text-sm">${c.name}</strong>
            <span class="badge ${c.track === "SQL" ? "badge-blue" : "badge-purple"}">${c.track}</span>
          </div>
          <p class="text-xs text-muted">${c.note}</p>
          <div class="flex items-center justify-between mt-1">
            <span class="text-xs text-faint">${c.phase}</span>
            <span class="badge ${badgeCls}">${c.status}</span>
          </div>
        </div>`;
    })
    .join("");

  return `
    <div class="page-header">
      <div>
        <h1 class="page-title">Connectors</h1>
        <p class="page-subtitle">Extensible SQL &amp; NoSQL coverage catalog with honest capability status</p>
      </div>
      <div class="tabs">
        ${[
          ["ALL", "All"],
          ["VERIFIED", "Provider verified"],
          ["SQL", "SQL Track"],
          ["NoSQL", "NoSQL Track"],
        ].map(([id, label]) => `<button class="tab-btn ${filter === id ? "active" : ""}" data-set-state="connectorFilter:${id}">${label}</button>`).join("")}
      </div>
    </div>

    <div class="alert alert-info mb-4">${icon("info", 16)}<div><strong>Pair coverage policy:</strong> Provider verification confirms connection, discovery, and bounded read/write tests. Source-to-target migration pairs are enabled only after pair-specific contract and integration tests pass.</div></div>

    <div class="connector-grid">${cards}</div>`;
};
