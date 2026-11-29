import { NavLink, Outlet, useLocation } from "react-router-dom";
import { Activity, BarChart3, GitBranch, LayoutGrid, LogOut, ScrollText, Settings as Cog } from "lucide-react";
import { Badge, Brand, Button, Shell } from "@gitops/design-system";
import { useAuth } from "../auth/AuthContext";

const NAV = [
  { to: "/", label: "Overview", icon: <LayoutGrid /> },
  { to: "/delivery", label: "Progressive delivery", icon: <GitBranch /> },
  { to: "/dora", label: "DORA metrics", icon: <BarChart3 /> },
  { to: "/audit", label: "Audit log", icon: <ScrollText /> },
  { to: "/settings", label: "Settings", icon: <Cog /> },
];

const TITLES: Record<string, string> = {
  "/": "Overview", "/delivery": "Progressive delivery", "/dora": "DORA metrics", "/audit": "Audit log", "/settings": "Settings",
};

export function Layout() {
  const { me, canOperate, signOut } = useAuth();
  const { pathname } = useLocation();
  return (
    <Shell
      sidebar={
        <>
          <Brand mark={<Activity size={16} strokeWidth={2.4} />} name="Release Control" sub="GitOps · Progressive delivery" />
          <div className="ds-nav-label">Workspace</div>
          {NAV.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.to === "/"} className={({ isActive }) => `ds-nav-link${isActive ? " active" : ""}`}>
              {n.icon}
              {n.label}
            </NavLink>
          ))}
          <div className="ds-sidebar-footer">
            <div className="ds-row" style={{ justifyContent: "space-between" }}>
              <div>
                <div style={{ fontSize: 13, fontWeight: 500 }}>{me?.username}</div>
                <div className="subtle" style={{ fontSize: 12 }}>{canOperate ? "Operator" : "Viewer · read only"}</div>
              </div>
              <Button variant="ghost" size="sm" onClick={signOut} aria-label="Sign out" icon={<LogOut />} />
            </div>
          </div>
        </>
      }
      topbar={
        <>
          <nav className="ds-breadcrumb" aria-label="Breadcrumb">
            <span>cloudcart</span>
            <span className="subtle">/</span>
            <strong>{TITLES[pathname] ?? "Release Control"}</strong>
          </nav>
          <Badge tone={canOperate ? "accent" : "neutral"} dot={false}>{canOperate ? "Operator access" : "Read-only access"}</Badge>
        </>
      }
    >
      <Outlet />
    </Shell>
  );
}
