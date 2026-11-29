/** Mirrors the CloudCart REST contract (io.cloudcart.api), versioned under /api/v1. */
export interface Product {
  id: number; sku: string; name: string; category: string; price: number; stock: number; lowStockThreshold: number; lowStock: boolean;
}
export interface Customer { id: number; name: string; email: string; city: string }
export interface OrderLine { productId: number; sku: string; name: string; quantity: number; unitPrice: number }
export interface Order {
  orderId: number; status: "COMPLETED" | "FAILED"; total: number; failureReason: string | null; customer: string;
  servedByVersion: string; createdAt: string; lines: OrderLine[];
}
export interface DayRevenue { day: string; date: string; revenue: number }
export interface Dashboard {
  totalRevenue: number; orderCount: number; completedOrders: number; failedOrders: number; productCount: number;
  customerCount: number; lowStockCount: number; weeklyRevenue: DayRevenue[]; recentOrders: Order[];
}
export type FaultMode = "NORMAL" | "HIGH_LATENCY" | "HTTP_ERRORS" | "TRANSACTION_FAILURE" | "CPU_STRESS" | "MEMORY_STRESS";
export interface FaultState {
  mode: FaultMode; activatedAt: string | null; expiresAt: string | null; activatedBy: string | null;
  labEnabled: boolean; injectionPermitted: boolean; podRole: string; scope: string;
}
export interface FaultModeInfo { mode: FaultMode; behaviour: string; expectedMeasurement: string }
export interface ReleaseInfo { application: string; version: string; revision: string; environment: string; podRole: string; faultMode: FaultMode }
