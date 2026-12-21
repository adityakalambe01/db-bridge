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

export function StatusBarChart({ data }: { data: ChartDatum[] }) {
  const total = data.reduce((sum, item) => sum + item.count, 0);
  if (total === 0) {
    return (
      <div className="flex h-56 items-center justify-center rounded-md border border-dashed border-subtle text-sm text-faint">
        Load live jobs to visualize migration status distribution.
      </div>
    );
  }
  return (
    <div className="h-56 w-full" role="img" aria-label="Migration jobs by status bar chart">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 8, right: 12, left: -16, bottom: 0 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="var(--border-subtle)" />
          <XAxis dataKey="label" tick={{ fill: "var(--text-muted)", fontSize: 12 }} />
          <YAxis allowDecimals={false} tick={{ fill: "var(--text-muted)", fontSize: 12 }} />
          <Tooltip
            contentStyle={{
              backgroundColor: "var(--bg-card)",
              borderColor: "var(--border-strong)",
              borderRadius: 8,
              color: "var(--text-primary)",
              fontSize: 12,
            }}
          />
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
      <div className="flex h-56 items-center justify-center rounded-md border border-dashed border-subtle text-sm text-faint">
        No processed records yet.
      </div>
    );
  }
  return (
    <div className="h-56 w-full" role="img" aria-label="Processed records breakdown donut chart">
      <ResponsiveContainer width="100%" height="100%">
        <PieChart>
          <Pie
            data={data}
            dataKey="count"
            nameKey="label"
            cx="50%"
            cy="50%"
            innerRadius={52}
            outerRadius={80}
            paddingAngle={3}
          >
            {data.map((entry) => (
              <Cell key={entry.label} fill={entry.color} />
            ))}
          </Pie>
          <Tooltip
            contentStyle={{
              backgroundColor: "var(--bg-card)",
              borderColor: "var(--border-strong)",
              borderRadius: 8,
              color: "var(--text-primary)",
              fontSize: 12,
            }}
          />
        </PieChart>
      </ResponsiveContainer>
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
