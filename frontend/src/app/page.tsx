import Link from "next/link";

export default function Home() {
  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <aside className="fixed inset-y-0 left-0 w-64 border-r border-slate-800 bg-slate-950 p-5">
        <div className="mb-8">
          <p className="text-lg font-semibold">DB Bridge</p>
          <p className="text-xs uppercase tracking-widest text-slate-500">Migration Platform</p>
        </div>
        <nav className="space-y-1 text-sm">
          {["Overview", "Connections", "Migrations", "Schema Explorer", "Migration History", "Reports", "Connectors", "Settings"].map((item, index) => (
            <div key={item} className={`rounded-md px-3 py-2 ${index === 0 ? "bg-slate-800 text-white" : "text-slate-400"}`}>
              {item}
            </div>
          ))}
        </nav>
        <Link href="/settings" className="mt-4 block rounded-md px-3 py-2 text-sm text-slate-400 hover:bg-slate-800">
          Open account settings
        </Link>
      </aside>
      <main className="ml-64 px-8 py-6">
        <header className="mb-8 flex items-center justify-between">
          <div>
            <h1 className="text-2xl font-semibold">Overview</h1>
            <p className="mt-1 text-sm text-slate-400">Database migration control center</p>
          </div>
          <button className="rounded-md bg-blue-600 px-4 py-2 text-sm font-medium" disabled>
            New migration
          </button>
        </header>
        <section className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          {["Connections", "Active migrations", "Completed", "Failed"].map((label) => (
            <div key={label} className="rounded-lg border border-slate-800 bg-slate-900 p-5">
              <p className="text-sm text-slate-400">{label}</p>
              <p className="mt-3 text-2xl font-semibold text-slate-500">Unavailable</p>
            </div>
          ))}
        </section>
        <section className="mt-6 rounded-lg border border-slate-800 bg-slate-900 p-6">
          <h2 className="font-medium">Foundation status</h2>
          <p className="mt-2 text-sm text-slate-400">
            Backend and frontend foundations are initialized. Connection, migration, and reporting data will appear when implemented.
          </p>
        </section>
      </main>
    </div>
  );
}
