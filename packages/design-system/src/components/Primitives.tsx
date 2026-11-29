import { forwardRef, type ButtonHTMLAttributes, type ReactNode } from "react";

export type Tone = "neutral" | "success" | "warning" | "danger" | "info" | "accent";

export function Badge({ tone = "neutral", dot = true, live = false, children }: {
  tone?: Tone; dot?: boolean; live?: boolean; children: ReactNode;
}) {
  return (
    <span className={`ds-badge ${tone}${live ? " live" : ""}`}>
      {dot && <span className="ds-badge-dot" aria-hidden />}
      {children}
    </span>
  );
}

export function Card({ title, description, actions, footer, children, padded = true, className = "" }: {
  title?: ReactNode; description?: ReactNode; actions?: ReactNode; footer?: ReactNode;
  children?: ReactNode; padded?: boolean; className?: string;
}) {
  return (
    <section className={`ds-card ${className}`}>
      {(title || actions) && (
        <div className="ds-card-header">
          <div>
            {title && <h2 className="ds-card-title">{title}</h2>}
            {description && <p className="ds-card-desc">{description}</p>}
          </div>
          {actions && <div className="ds-row">{actions}</div>}
        </div>
      )}
      {padded ? <div className="ds-card-body">{children}</div> : children}
      {footer && <div className="ds-card-footer">{footer}</div>}
    </section>
  );
}

export function Stat({ label, value, unit, foot, icon }: {
  label: ReactNode; value: ReactNode; unit?: string; foot?: ReactNode; icon?: ReactNode;
}) {
  return (
    <section className="ds-card ds-stat">
      <div className="ds-stat-label">{icon}{label}</div>
      <div className="ds-stat-value">{value}{unit && <span className="ds-stat-unit">{unit}</span>}</div>
      {foot && <div className="ds-stat-foot">{foot}</div>}
    </section>
  );
}

export type ButtonVariant = "default" | "primary" | "accent" | "danger" | "ghost";

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ButtonVariant; size?: "sm"; icon?: ReactNode };

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = "default", size, icon, children, className = "", ...rest }, ref) {
  const cls = ["ds-btn", variant === "default" ? "" : variant, size ?? "", className].filter(Boolean).join(" ");
  return (
    <button ref={ref} type="button" className={cls} {...rest}>
      {icon}
      {children}
    </button>
  );
});

export function Segmented<T extends string>({ value, options, onChange, label }: {
  value: T; options: { value: T; label: string }[]; onChange: (v: T) => void; label: string;
}) {
  return (
    <div className="ds-segmented" role="group" aria-label={label}>
      {options.map((o) => (
        <button key={o.value} type="button" aria-pressed={o.value === value} onClick={() => onChange(o.value)}>
          {o.label}
        </button>
      ))}
    </div>
  );
}

export function Meter({ value, label, color }: { value: number; label: string; color?: string }) {
  const v = Math.max(0, Math.min(100, value));
  return (
    <div className="ds-meter" role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={v} aria-label={label}>
      <span style={{ width: `${v}%`, background: color }} />
    </div>
  );
}

export function KeyValue({ items }: { items: [ReactNode, ReactNode][] }) {
  return (
    <dl className="ds-kv">
      {items.map(([k, v], i) => (
        <div key={i} style={{ display: "contents" }}>
          <dt>{k}</dt>
          <dd>{v}</dd>
        </div>
      ))}
    </dl>
  );
}

export function Skeleton({ height = 16, width = "100%" }: { height?: number; width?: number | string }) {
  return <div className="ds-skeleton" style={{ height, width }} aria-hidden />;
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="ds-empty">{children}</div>;
}
