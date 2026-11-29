import { useId, useMemo, useState } from "react";

/**
 * Small, dependency-free SVG charts. Responsive via viewBox, theme-aware via CSS variables,
 * accessible via role="img" + aria-label and a visually hidden data table.
 */

export interface Series {
  key: string;
  label: string;
  color: string;
  values: (number | null)[];
}

function niceMax(v: number): number {
  if (v <= 0) return 1;
  const p = Math.pow(10, Math.floor(Math.log10(v)));
  const n = v / p;
  return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * p;
}

export function BarChart({ labels, values, height = 200, color = "var(--chart-1)", format = (v: number) => String(v), label }: {
  labels: string[]; values: number[]; height?: number; color?: string; format?: (v: number) => string; label: string;
}) {
  const [hover, setHover] = useState<number | null>(null);
  const W = 640, H = height, P = { t: 12, r: 8, b: 26, l: 44 };
  const max = niceMax(Math.max(0, ...values));
  const iw = W - P.l - P.r, ih = H - P.t - P.b;
  const bw = iw / Math.max(values.length, 1);
  const ticks = [0, 0.25, 0.5, 0.75, 1];
  return (
    <figure style={{ margin: 0 }}>
      <svg className="ds-chart" viewBox={`0 0 ${W} ${H}`} width="100%" role="img" aria-label={label}>
        {ticks.map((t) => {
          const y = P.t + ih - ih * t;
          return (
            <g key={t}>
              <line className="grid" x1={P.l} x2={W - P.r} y1={y} y2={y} />
              <text x={P.l - 8} y={y + 4} textAnchor="end">{format(max * t)}</text>
            </g>
          );
        })}
        {values.map((v, i) => {
          const h = (v / max) * ih;
          const x = P.l + i * bw + bw * 0.22;
          return (
            <g key={i} onMouseEnter={() => setHover(i)} onMouseLeave={() => setHover(null)}>
              <rect x={P.l + i * bw} y={P.t} width={bw} height={ih} fill="transparent" />
              <rect x={x} y={P.t + ih - h} width={bw * 0.56} height={Math.max(h, v > 0 ? 2 : 0)} rx={4}
                fill={color} opacity={hover === null || hover === i ? 1 : 0.45} style={{ transition: "opacity 120ms" }} />
              <text x={P.l + i * bw + bw / 2} y={H - 8} textAnchor="middle">{labels[i]}</text>
              {hover === i && (
                <text x={x + bw * 0.28} y={P.t + ih - h - 6} textAnchor="middle" style={{ fill: "var(--text)", fontWeight: 600 }}>
                  {format(v)}
                </text>
              )}
            </g>
          );
        })}
      </svg>
      <table className="sr-only">
        <tbody>{labels.map((l, i) => <tr key={l}><th>{l}</th><td>{format(values[i] ?? 0)}</td></tr>)}</tbody>
      </table>
    </figure>
  );
}

export function LineChart({ labels, series, height = 220, format = (v: number) => String(v), label, yMax }: {
  labels: string[]; series: Series[]; height?: number; format?: (v: number) => string; label: string; yMax?: number;
}) {
  const id = useId();
  const [hover, setHover] = useState<number | null>(null);
  const W = 640, H = height, P = { t: 14, r: 12, b: 26, l: 44 };
  const iw = W - P.l - P.r, ih = H - P.t - P.b;
  const max = useMemo(() => yMax ?? niceMax(Math.max(0, ...series.flatMap((s) => s.values.filter((v): v is number => v != null)))), [series, yMax]);
  const x = (i: number) => P.l + (labels.length <= 1 ? iw / 2 : (iw * i) / (labels.length - 1));
  const y = (v: number) => P.t + ih - (v / max) * ih;
  const path = (vals: (number | null)[]) =>
    vals.reduce<string>((d, v, i) => (v == null ? d : d + `${d === "" || vals[i - 1] == null ? "M" : "L"}${x(i).toFixed(1)},${y(v).toFixed(1)}`), "");
  return (
    <figure style={{ margin: 0 }}>
      <svg className="ds-chart" viewBox={`0 0 ${W} ${H}`} width="100%" role="img" aria-label={label}
        onMouseLeave={() => setHover(null)}>
        <defs>
          {series.map((s) => (
            <linearGradient key={s.key} id={`${id}-${s.key}`} x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" stopColor={s.color} stopOpacity="0.18" />
              <stop offset="100%" stopColor={s.color} stopOpacity="0" />
            </linearGradient>
          ))}
        </defs>
        {[0, 0.25, 0.5, 0.75, 1].map((t) => (
          <g key={t}>
            <line className="grid" x1={P.l} x2={W - P.r} y1={P.t + ih - ih * t} y2={P.t + ih - ih * t} />
            <text x={P.l - 8} y={P.t + ih - ih * t + 4} textAnchor="end">{format(max * t)}</text>
          </g>
        ))}
        {labels.map((l, i) => (
          <text key={l + i} x={x(i)} y={H - 8} textAnchor="middle">{l}</text>
        ))}
        {series.map((s) => {
          const d = path(s.values);
          const first = s.values.findIndex((v) => v != null);
          let last = -1;
          s.values.forEach((v, i) => { if (v != null) last = i; });
          return (
            <g key={s.key}>
              {series.length === 1 && d && first >= 0 && (
                <path d={`${d}L${x(last)},${P.t + ih}L${x(first)},${P.t + ih}Z`} fill={`url(#${id}-${s.key})`} />
              )}
              <path d={d} fill="none" stroke={s.color} strokeWidth={2} strokeLinejoin="round" strokeLinecap="round" />
              {s.values.map((v, i) => v != null && (
                <circle key={i} cx={x(i)} cy={y(v)} r={hover === i ? 4 : 2.5} fill="var(--surface)" stroke={s.color} strokeWidth={2} />
              ))}
            </g>
          );
        })}
        {labels.map((_, i) => (
          <rect key={i} x={x(i) - iw / labels.length / 2} y={P.t} width={iw / labels.length} height={ih} fill="transparent"
            onMouseEnter={() => setHover(i)} />
        ))}
        {hover !== null && (
          <g pointerEvents="none">
            <line x1={x(hover)} x2={x(hover)} y1={P.t} y2={P.t + ih} stroke="var(--border-strong)" strokeDasharray="3 3" />
            {series.map((s, k) => {
              const v = s.values[hover];
              return v == null ? null : (
                <text key={s.key} x={Math.min(x(hover) + 8, W - 120)} y={P.t + 14 + k * 15} style={{ fill: s.color, fontWeight: 600 }}>
                  {s.label}: {format(v)}
                </text>
              );
            })}
          </g>
        )}
      </svg>
      {series.length > 1 && (
        <div className="ds-legend">
          {series.map((s) => <span key={s.key}><i style={{ background: s.color }} />{s.label}</span>)}
        </div>
      )}
    </figure>
  );
}

export function Sparkline({ values, color = "var(--chart-1)", height = 32 }: { values: (number | null)[]; color?: string; height?: number }) {
  const W = 120, H = height;
  const nums = values.filter((v): v is number => v != null);
  if (nums.length < 2) return <svg viewBox={`0 0 ${W} ${H}`} width={W} height={H} aria-hidden />;
  const min = Math.min(...nums), max = Math.max(...nums);
  const span = max - min || 1;
  const pts = values.map((v, i) => (v == null ? null : [(W * i) / (values.length - 1), H - 3 - ((v - min) / span) * (H - 6)] as const));
  const d = pts.reduce<string>((acc, p) => (p ? acc + `${acc ? "L" : "M"}${p[0].toFixed(1)},${p[1].toFixed(1)}` : acc), "");
  return (
    <svg viewBox={`0 0 ${W} ${H}`} width={W} height={H} aria-hidden>
      <path d={d} fill="none" stroke={color} strokeWidth={1.6} strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
