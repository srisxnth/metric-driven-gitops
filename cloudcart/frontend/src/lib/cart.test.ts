import { describe, expect, it } from "vitest";
import { cartTotal, clampQuantity, toOrderLines } from "./cart";
import type { Product } from "../api/types";

const p = (id: number, price: number): Product => ({ id, sku: `S${id}`, name: `P${id}`, category: "c", price, stock: 10, lowStockThreshold: 1, lowStock: false });

describe("cart", () => {
  it("totals quantities by price", () => {
    expect(cartTotal([p(1, 2999), p(2, 999)], { 1: 1, 2: 3 })).toBe(5996);
  });
  it("drops empty lines and clamps to the API range", () => {
    expect(toOrderLines({ 3: 0, 2: 150, 1: 2 })).toEqual([{ productId: 1, quantity: 2 }, { productId: 2, quantity: 100 }]);
    expect(clampQuantity(-4)).toBe(0);
  });
});
