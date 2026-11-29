import type { Product } from "../api/types";

export type Quantities = Record<number, number>;

/** Clamp a quantity to the API's accepted range (1..100 per line; 0 removes the line). */
export function clampQuantity(q: number): number {
  return Math.max(0, Math.min(100, Math.trunc(q)));
}

export function cartTotal(products: Product[], qty: Quantities): number {
  return products.reduce((sum, p) => sum + (qty[p.id] ?? 0) * p.price, 0);
}

/** Order lines for POST /api/v1/orders: only positive quantities, stable product order. */
export function toOrderLines(qty: Quantities): { productId: number; quantity: number }[] {
  return Object.entries(qty)
    .map(([id, q]) => ({ productId: Number(id), quantity: clampQuantity(q) }))
    .filter((l) => l.quantity > 0)
    .sort((a, b) => a.productId - b.productId);
}
