import type { ReactNode } from "react";

export interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
}

export function Shell({ sidebar, topbar, children }: { sidebar: ReactNode; topbar: ReactNode; children: ReactNode }) {
  return (
    <div className="ds-shell">
      <aside className="ds-sidebar" aria-label="Primary">{sidebar}</aside>
      <div className="ds-main">
        <header className="ds-topbar">{topbar}</header>
        <main className="ds-content" id="main">{children}</main>
      </div>
    </div>
  );
}

export function Brand({ mark, name, sub }: { mark: ReactNode; name: string; sub?: string }) {
  return (
    <div className="ds-brand">
      <span className="ds-brand-mark" aria-hidden>{mark}</span>
      <span>
        <div className="ds-brand-name">{name}</div>
        {sub && <div className="ds-brand-sub">{sub}</div>}
      </span>
    </div>
  );
}

export function PageHeader({ title, description, actions }: { title: string; description?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="ds-page-header">
      <div>
        <h1 className="ds-page-title">{title}</h1>
        {description && <p className="ds-page-desc">{description}</p>}
      </div>
      {actions && <div className="ds-row">{actions}</div>}
    </div>
  );
}
