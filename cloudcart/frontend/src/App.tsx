import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { ToastProvider } from "@gitops/design-system";
import { Layout } from "./components/Layout";
import { Customers } from "./pages/Customers";
import { Dashboard } from "./pages/Dashboard";
import { FaultLab } from "./pages/FaultLab";
import { Inventory } from "./pages/Inventory";
import { Orders } from "./pages/Orders";
import { Products } from "./pages/Products";

export function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Dashboard />} />
            <Route path="products" element={<Products />} />
            <Route path="orders" element={<Orders />} />
            <Route path="inventory" element={<Inventory />} />
            <Route path="customers" element={<Customers />} />
            <Route path="fault-lab" element={<FaultLab />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Route>
        </Routes>
      </ToastProvider>
    </BrowserRouter>
  );
}
