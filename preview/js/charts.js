window.PREVIEW_CHARTS = {
  barChart(items) {
    const max = Math.max(1, ...items.map((d) => d.count));
    const width = 460;
    const height = 190;
    const padL = 34;
    const padB = 34;
    const padT = 16;
    const chartW = width - padL - 16;
    const chartH = height - padB - padT;
    const gap = chartW / items.length;
    const barW = Math.min(48, gap * 0.56);

    const grid = [0, 0.5, 1]
      .map((ratio) => {
        const y = padT + chartH * (1 - ratio);
        const val = Math.round(max * ratio);
        return `
          <line x1="${padL}" y1="${y}" x2="${width - 10}" y2="${y}" stroke="var(--border-subtle)" stroke-dasharray="3 3"/>
          <text x="${padL - 8}" y="${y + 4}" text-anchor="end" fill="var(--text-faint)" font-size="11">${val}</text>`;
      })
      .join("");

    const bars = items
      .map((d, idx) => {
        const h = Math.max(4, (d.count / max) * chartH);
        const x = padL + idx * gap + (gap - barW) / 2;
        const y = padT + chartH - h;
        return `
          <rect x="${x}" y="${y}" width="${barW}" height="${h}" rx="5" fill="${d.color}"/>
          <text x="${x + barW / 2}" y="${y - 6}" text-anchor="middle" fill="var(--text-primary)" font-size="11" font-weight="600">${d.count}</text>
          <text x="${x + barW / 2}" y="${height - 12}" text-anchor="middle" fill="var(--text-muted)" font-size="11">${d.label}</text>`;
      })
      .join("");

    return `
      <svg viewBox="0 0 ${width} ${height}" width="100%" style="max-height:210px" role="img" aria-label="Migration jobs by status">
        ${grid}
        ${bars}
      </svg>`;
  },

  donutChart(items, centerLabel, centerValue) {
    const total = items.reduce((s, d) => s + d.count, 0) || 1;
    const r = 64;
    const cx = 92;
    const cy = 92;
    const circ = 2 * Math.PI * r;
    let offset = 0;

    const segs = items
      .map((d) => {
        const len = (d.count / total) * circ;
        const svg = `<circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="${d.color}" stroke-width="22" stroke-dasharray="${len} ${circ}" stroke-dashoffset="${-offset}" transform="rotate(-90 ${cx} ${cy})"/>`;
        offset += len;
        return svg;
      })
      .join("");

    const legend = items
      .map((d) => {
        const pct = ((d.count / total) * 100).toFixed(1);
        return `<span><span class="legend-dot" style="background:${d.color}"></span>${d.label}: <strong>${d.count.toLocaleString()}</strong> (${pct}%)</span>`;
      })
      .join("");

    return `
      <div class="flex flex-wrap items-center gap-4">
        <svg viewBox="0 0 184 184" width="176" height="176" role="img" aria-label="Record outcome distribution">
          ${segs}
          <text x="${cx}" y="${cy - 4}" text-anchor="middle" fill="var(--text-primary)" font-size="18" font-weight="600">${centerValue}</text>
          <text x="${cx}" y="${cy + 14}" text-anchor="middle" fill="var(--text-faint)" font-size="11">${centerLabel}</text>
        </svg>
        <div class="stack-sm text-sm">${legend}</div>
      </div>`;
  },

  stageBars(stages) {
    return stages
      .map(
        (s) => `
        <div class="stage-row">
          <span class="text-secondary">${s.name}</span>
          <div class="progress-track"><div class="progress-fill" style="width:${s.pct}%"></div></div>
          <span class="text-faint mono" style="text-align:right">${(s.ms / 1000).toFixed(1)}s</span>
        </div>`
      )
      .join("");
  },
};
