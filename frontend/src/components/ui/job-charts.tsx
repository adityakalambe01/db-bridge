"use client";

import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";

export type ChartDatum = {
  label: string;
  count: number;
  color: string;
};

const tooltipStyle = {
  backgroundColor: "var(--bg-card)",
  borderColor: "var(--border-strong)",
  borderRadius: 10,
  color: "var(--text-primary)",
  fontSize: 12,
  boxShadow: "0 8px 24px rgba(0, 0, 0, 0.3)",
};

export function StatusBarChart({ data }: { data: ChartDatum[] }) {
  const total = data.reduce((sum, item) => sum + item.count, 0);
  if (total === 0) {
    return (
      <div className="flex h-56 items-center justify-center rounded-lg border border-dashed border-subtle bg-input/40 text-xs text-faint">
        Load live jobs to visualize migration status distribution.
      </div>
    );
  }
  return (
    <div className="h-56 w-full" role="img" aria-label="Migration jobs by status bar chart">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 10, right: 8, left: -18, bottom: 0 }} barCategoryGap="28%">
          <CartesianGrid vertical={false} strokeDasharray="3 3" stroke="var(--border-subtle)" />
          <XAxis
            dataKey="label"
            axisLine={false}
            tickLine={false}
            tick={{ fill: "var(--text-muted)", fontSize: 12 }}
          />
          <YAxis
            allowDecimals={false}
            axisLine={false}
            tickLine={false}
            tick={{ fill: "var(--text-faint)", fontSize: 11 }}
          />
          <Tooltip cursor={{ fill: "var(--bg-muted)", opacity: 0.45 }} contentStyle={tooltipStyle} />
          <Bar dataKey="count" radius={[6, 6, 0, 0]}>
            {data.map((entry) => (
              <Cell key={entry.label} fill={entry.color} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
      <ChartDataTable caption="Migration jobs by status" data={data} />
    </div>
  );
}

export function RecordsDonutChart({ data }: { data: ChartDatum[] }) {
  const total = data.reduce((sum, item) => sum + item.count, 0);
  if (total === 0) {
    return (
      <div className="flex h-56 items-center justify-center rounded-lg border border-dashed border-subtle bg-input/40 text-xs text-faint">
        No processed records yet.
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-4 sm:flex-row sm:items-center" role="img" aria-label="Processed records breakdown donut chart">
      <div className="relative h-48 w-full sm:w-52">
        <ResponsiveContainer width="100%" height="100%">
          <PieChart>
            <Pie
              data={data}
              dataKey="count"
              nameKey="label"
              cx="50%"
              cy="50%"
              innerRadius={56}
              outerRadius={80}
              paddingAngle={3}
              stroke="none"
            >
              {data.map((entry) => (
                <Cell key={entry.label} fill={entry.color} />
              ))}
            </Pie>
            <Tooltip contentStyle={tooltipStyle} />
          </PieChart>
        </ResponsiveContainer>
        <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
          <span className="text-xl font-semibold tabular-nums text-primary">
            {total.toLocaleString()}
          </span>
          <span className="text-[11px] text-faint">records</span>
        </div>
      </div>

      <div className="flex flex-1 flex-col gap-2.5 text-xs">
        {data.map((entry) => {
          const pct = ((entry.count / total) * 100).toFixed(1);
          return (
            <div key={entry.label} className="flex items-center justify-between gap-3 rounded-lg border border-subtle bg-input/50 px-3 py-2">
              <span className="flex items-center gap-2 text-secondary">
                <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: entry.color }} />
                {entry.label}
              </span>
              <span className="font-mono font-medium tabular-nums text-primary">
                {entry.count.toLocaleString()} <span className="text-faint">({pct}%)</span>
              </span>
            </div>
          );
        })}
      </div>
      <ChartDataTable caption="Processed records breakdown" data={data} />
    </div>
  );
}

function ChartDataTable({ caption, data }: { caption: string; data: ChartDatum[] }) {
  return (
    <table className="sr-only">
      <caption>{caption}</caption>
      <thead>
        <tr>
          <th scope="col">Category</th>
          <th scope="col">Count</th>
        </tr>
      </thead>
      <tbody>
        {data.map((entry) => (
          <tr key={entry.label}>
            <td>{entry.label}</td>
            <td>{entry.count}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
