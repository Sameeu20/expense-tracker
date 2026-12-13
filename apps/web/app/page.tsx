import { api } from "@/lib/api";

export const dynamic = "force-dynamic";

async function loadApiStatus() {
  try {
    const meta = await api.meta();
    return { ok: true as const, meta };
  } catch {
    return { ok: false as const };
  }
}

export default async function HomePage() {
  const status = await loadApiStatus();

  return (
    <main className="container">
      <h1>Expense Tracker</h1>
      <p className="lead">Track spending, stay under budget, keep your streak.</p>

      <section className="card" aria-live="polite">
        <h2>Core API</h2>
        {status.ok ? (
          <p>
            Connected to <strong>{status.meta.name}</strong> ({status.meta.version}). Defaults:{" "}
            {status.meta.defaultCurrency}, {status.meta.defaultTimeZone}.
          </p>
        ) : (
          <p className="warn">Not reachable. Start it with <code>docker compose up</code>.</p>
        )}
      </section>
    </main>
  );
}
