/** Formatting helpers shared by both apps. All return an em dash for missing data, never "0" or "NaN". */
export const DASH = "—";

export function isNum(v: unknown): v is number {
  return typeof v === "number" && Number.isFinite(v);
}

export function fmtNumber(v: number | null | undefined, digits = 0): string {
  if (!isNum(v)) return DASH;
  return v.toLocaleString("en-US", { minimumFractionDigits: digits, maximumFractionDigits: digits });
}

export function fmtPercent(v: number | null | undefined, digits = 1): string {
  return isNum(v) ? `${fmtNumber(v, digits)}%` : DASH;
}

export function fmtCurrency(v: number | null | undefined): string {
  if (!isNum(v)) return DASH;
  return v.toLocaleString("en-US", { style: "currency", currency: "USD" });
}

export function fmtDuration(minutes: number | null | undefined): string {
  if (!isNum(minutes)) return DASH;
  if (minutes < 1) return `${Math.round(minutes * 60)}s`;
  if (minutes < 60) return `${fmtNumber(minutes, 1)} min`;
  const h = minutes / 60;
  if (h < 48) return `${fmtNumber(h, 1)} h`;
  return `${fmtNumber(h / 24, 1)} d`;
}

export function fmtRelative(iso: string | null | undefined, now: number = Date.now()): string {
  if (!iso) return DASH;
  const t = Date.parse(iso);
  if (Number.isNaN(t)) return DASH;
  const s = Math.round((now - t) / 1000);
  if (s < 5) return "just now";
  if (s < 60) return `${s}s ago`;
  const m = Math.round(s / 60);
  if (m < 60) return `${m}m ago`;
  const h = Math.round(m / 60);
  if (h < 24) return `${h}h ago`;
  return `${Math.round(h / 24)}d ago`;
}

export function fmtTime(iso: string | null | undefined): string {
  if (!iso) return DASH;
  const d = new Date(iso);
  return Number.isNaN(d.getTime())
    ? DASH
    : d.toLocaleString("en-GB", { day: "2-digit", month: "short", hour: "2-digit", minute: "2-digit", second: "2-digit" });
}

export function shortSha(s: string | null | undefined, n = 7): string {
  return s ? s.slice(0, n) : DASH;
}

/** Image reference -> tag or digest suffix, e.g. ghcr.io/o/app:v1.2.0 -> v1.2.0 */
export function imageTag(ref: string | null | undefined): string {
  if (!ref) return DASH;
  const at = ref.indexOf("@");
  if (at >= 0) return ref.slice(at + 1, at + 20);
  const i = ref.lastIndexOf(":");
  return i > ref.lastIndexOf("/") ? ref.slice(i + 1) : "latest";
}
