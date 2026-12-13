import type { CategorySpend, MonthlyReport, ReportSummary } from "@expense-tracker/api-client";
import { formatDate, formatMoney } from "@/lib/format";

/** A round axis maximum at or above the data maximum: 1, 2 or 5 times a power of ten. */
function niceMax(value: number) {
  if (value <= 0) return 1;
  const power = 10 ** Math.floor(Math.log10(value));
  for (const step of [1, 2, 5, 10]) {
    if (step * power >= value) return step * power;
  }
  return 10 * power;
}

/** A bar with 4px rounded top corners, anchored square to the baseline. */
function barPath(x: number, y: number, width: number, height: number) {
  if (height <= 0) return "";
  const r = Math.min(4, width / 2, height);
  return `M${x},${y + height}V${y + r}Q${x},${y} ${x + r},${y}H${x + width - r}Q${x + width},${y} ${x + width},${y + r}V${y + height}Z`;
}

function shortMoney(minor: number, currency: string) {
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency,
    notation: "compact",
    minimumFractionDigits: 0,
    maximumFractionDigits: 1,
  }).format(minor / 100);
}

const W = 640;
const H = 200;
const PAD = { top: 12, right: 8, bottom: 24, left: 52 };

/** Spending per day. Each day has a hover target the full height of the plot. */
export function DailySpendChart({ daily, currency }: { daily: ReportSummary["daily"]; currency: string }) {
  if (daily.length === 0) return <p className="muted">No days to show yet.</p>;
  const max = niceMax(Math.max(...daily.map((d) => d.spentMinor)));
  const plotW = W - PAD.left - PAD.right;
  const plotH = H - PAD.top - PAD.bottom;
  const band = plotW / daily.length;
  const gap = Math.min(2, band * 0.25);
  const y = (v: number) => PAD.top + plotH - (v / max) * plotH;
  const labelled = new Set([0, Math.floor((daily.length - 1) / 2), daily.length - 1]);
  return (
    <figure className="chart">
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={`Spending per day, ${formatDate(daily[0].day)} to ${formatDate(daily[daily.length - 1].day)}`}>
        {[0, 0.5, 1].map((f) => (
          <g key={f}>
            <line className="chart-grid" x1={PAD.left} x2={W - PAD.right} y1={y(max * f)} y2={y(max * f)} />
            <text className="chart-axis" x={PAD.left - 8} y={y(max * f)} dy="0.32em" textAnchor="end">
              {shortMoney(max * f, currency)}
            </text>
          </g>
        ))}
        {daily.map((d, i) => {
          const x = PAD.left + i * band;
          return (
            <g key={d.day} className="chart-hit">
              <rect x={x} y={PAD.top} width={band} height={plotH} className="chart-hit-area" />
              <path className="chart-bar series-1" d={barPath(x + gap / 2, y(d.spentMinor), band - gap, PAD.top + plotH - y(d.spentMinor))} />
              <title>{`${formatDate(d.day)}: ${formatMoney(d.spent, currency)}`}</title>
              {labelled.has(i) && (
                <text className="chart-axis" x={x + band / 2} y={H - 6} textAnchor="middle">
                  {formatDate(d.day).replace(/ \d{4}$/, "")}
                </text>
              )}
            </g>
          );
        })}
        <line className="chart-baseline" x1={PAD.left} x2={W - PAD.right} y1={PAD.top + plotH} y2={PAD.top + plotH} />
      </svg>
    </figure>
  );
}

/** Spent and received per month, with a legend and a table view of the same numbers. */
export function MonthlyChart({ report }: { report: MonthlyReport }) {
  const { months, currency } = report;
  const max = niceMax(Math.max(...months.flatMap((m) => [m.spentMinor, m.receivedMinor])));
  const plotW = W - PAD.left - PAD.right;
  const plotH = H - PAD.top - PAD.bottom;
  const band = plotW / months.length;
  const barW = Math.min(28, (band - 12) / 2);
  const y = (v: number) => PAD.top + plotH - (v / max) * plotH;
  const label = (start: string) =>
    new Intl.DateTimeFormat("en-IN", { month: "short", timeZone: "UTC" }).format(new Date(`${start}T00:00:00Z`));
  return (
    <figure className="chart">
      <div className="chart-legend" aria-hidden="true">
        <span><i className="swatch series-1" /> Spent</span>
        <span><i className="swatch series-2" /> Received</span>
      </div>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Spent and received per month">
        {[0, 0.5, 1].map((f) => (
          <g key={f}>
            <line className="chart-grid" x1={PAD.left} x2={W - PAD.right} y1={y(max * f)} y2={y(max * f)} />
            <text className="chart-axis" x={PAD.left - 8} y={y(max * f)} dy="0.32em" textAnchor="end">
              {shortMoney(max * f, currency)}
            </text>
          </g>
        ))}
        {months.map((m, i) => {
          const center = PAD.left + i * band + band / 2;
          return (
            <g key={m.start} className="chart-hit">
              <rect x={PAD.left + i * band} y={PAD.top} width={band} height={plotH} className="chart-hit-area" />
              <path className="chart-bar series-1" d={barPath(center - barW - 1, y(m.spentMinor), barW, PAD.top + plotH - y(m.spentMinor))} />
              <path className="chart-bar series-2" d={barPath(center + 1, y(m.receivedMinor), barW, PAD.top + plotH - y(m.receivedMinor))} />
              <title>{`${formatDate(m.start)} to ${formatDate(m.end)}: spent ${formatMoney(m.spent, currency)}, received ${formatMoney(m.received, currency)}`}</title>
              <text className="chart-axis" x={center} y={H - 6} textAnchor="middle">{label(m.start)}</text>
            </g>
          );
        })}
        <line className="chart-baseline" x1={PAD.left} x2={W - PAD.right} y1={PAD.top + plotH} y2={PAD.top + plotH} />
      </svg>
      <details className="chart-table">
        <summary>Show as a table</summary>
        <table>
          <thead>
            <tr><th scope="col">Month</th><th scope="col">Spent</th><th scope="col">Received</th></tr>
          </thead>
          <tbody>
            {months.map((m) => (
              <tr key={m.start}>
                <th scope="row">{formatDate(m.start)} to {formatDate(m.end)}</th>
                <td>{formatMoney(m.spent, currency)}</td>
                <td>{formatMoney(m.received, currency)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}

/** Spending by category as labelled bars; subcategories open underneath. */
export function CategoryBreakdown({ categories, currency, limit }: {
  categories: CategorySpend[];
  currency: string;
  limit?: number;
}) {
  if (categories.length === 0) return <p className="muted">No spending in this period yet.</p>;
  const shown = limit ? categories.slice(0, limit) : categories;
  const max = Math.max(...categories.map((c) => c.spentMinor));
  return (
    <ul className="category-bars">
      {shown.map((c) => (
        <li key={c.id ?? "uncategorized"}>
          <CategoryBar category={c} max={max} currency={currency} />
          {!limit && c.children.length > 0 && (
            <details>
              <summary className="small">{c.children.length} subcategor{c.children.length === 1 ? "y" : "ies"}</summary>
              <ul className="category-bars nested">
                {c.children.map((child) => (
                  <li key={child.id}><CategoryBar category={child} max={max} currency={currency} /></li>
                ))}
              </ul>
            </details>
          )}
        </li>
      ))}
    </ul>
  );
}

function CategoryBar({ category, max, currency }: { category: CategorySpend; max: number; currency: string }) {
  return (
    <div className="category-bar">
      <span className="category-name">
        <span className="dot" style={{ background: category.colour ?? "var(--muted)" }} />
        {category.name}
      </span>
      <span className="category-bar-track" aria-hidden="true">
        <span className="series-1-bg" style={{ width: `${max ? (category.spentMinor / max) * 100 : 0}%` }} />
      </span>
      <span className="category-bar-value">
        {formatMoney(category.spent, currency)} <span className="muted small">{category.sharePercent}%</span>
      </span>
    </div>
  );
}
