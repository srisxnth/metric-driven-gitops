import { NavLink, Outlet, useLocation } from "react-router-dom";
import { Boxes, FlaskConical, LayoutDashboard, Package, ShoppingCart, Users } from "lucide-react";
import { Badge, Brand, Shell } from "@gitops/design-system";
import { api } from "../api/client";
import { usePoll } from "../api/usePoll";

const NAV = [
  { to: "/", label: "Dashboard", icon: <LayoutDashboard /> },
  { to: "/products", label: "Products", icon: <Package /> },
  { to: "/orders", label: "Orders", icon: <ShoppingCart /> },
  { to: "/inventory", label: "Inventory", icon: <Boxes /> },
  { to: "/customers", label: "Customers", icon: <Users /> },
];

const TITLES: Record<string, string> = {
  "/": "Dashboard", "/products": "Products", "/orders": "Orders", "/inventory": "Inventory", "/customers": "Customers", "/fault-lab": "Fault lab",
};

export function Layout() {
  const { pathname } = useLocation();
  const { data: release } = usePoll(api.release, 5000);
  const faulted = release && release.faultMode !== "NORMAL";
  return (
    <Shell
      sidebar={
        <>
          <Brand mark={<ShoppingCart size={15} strokeWidth={2.4} />} name="CloudCart" sub="Store operations" />
          <div className="ds-nav-label">Store</div>
          {NAV.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.to === "/"} className={({ isActive }) => `ds-nav-link${isActive ? " active" : ""}`}>
              {n.icon}{n.label}
            </NavLink>
          ))}
          <div className="ds-nav-label">Experiments</div>
          <NavLink to="/fault-lab" className={({ isActive }) => `ds-nav-link${isActive ? " active" : ""}`}>
            <FlaskConical />Fault lab
            {faulted && <span style={{ marginLeft: "auto" }}><Badge tone="danger" live>On</Badge></span>}
          </NavLink>
          <div className="ds-sidebar-footer">
            <div className="subtle" style={{ fontSize: 11, textTransform: "uppercase", letterSpacing: ".05em" }}>Serving revision</div>
            <div className="mono" style={{ fontSize: 13, fontWeight: 600, marginTop: 2 }}>{release?.version ?? "—"}</div>
            <div className="subtle mono" style={{ fontSize: 11 }}>{release ? `${release.revision.slice(0, 12)} · ${release.podRole}` : ""}</div>
          </div>
        </>
      }
      topbar={
        <>
          <nav className="ds-breadcrumb" aria-label="Breadcrumb">
            <span>cloudcart</span><span className="subtle">/</span><strong>{TITLES[pathname] ?? "CloudCart"}</strong>
          </nav>
          <div className="ds-row">
            {faulted && <Badge tone="danger" live>Fault active · {release.faultMode.replace("_", " ").toLowerCase()}</Badge>}
            <Badge dot={false}>{release?.environment ?? "local"}</Badge>
          </div>
        </>
      }
    >
      <Outlet />
    </Shell>
  );
}
