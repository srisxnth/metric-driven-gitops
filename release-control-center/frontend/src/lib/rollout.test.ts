import { describe, expect, it } from "vitest";
import { gaugePosition, marginLabel, thresholdLabel, valueLabel } from "./rollout";
import type { GateResult } from "../api/types";

const gate = (unit: "%" | "ms", comparison: "AT_LEAST" | "AT_MOST", threshold: number, value: number | null, margin: number | null): GateResult => ({
  gate: { id: "g", name: "g", unit, comparison, threshold, minSamples: 30, requirement: "REQ" },
  reading: { value, sampleCount: 100, query: "q", window: "2m", observedAt: "" },
  status: value == null ? "INCONCLUSIVE" : "PASS",
  margin,
  reason: "",
});

describe("gate presentation", () => {
  it("renders the report's Table 7.1 values", () => {
    const http = gate("%", "AT_LEAST", 98, 99.8, 1.8);
    const p95 = gate("ms", "AT_MOST", 500, 145, 355);
    expect(thresholdLabel(http.gate)).toBe("≥ 98%");
    expect(thresholdLabel(p95.gate)).toBe("≤ 500 ms");
    expect(valueLabel(http)).toBe("99.8%");
    expect(marginLabel(http)).toBe("+1.8 pp");
    expect(marginLabel(p95)).toBe("+355 ms");
  });

  it("never renders missing data as a number", () => {
    const g = gate("%", "AT_LEAST", 98, null, null);
    expect(valueLabel(g)).toBe("No data");
    expect(marginLabel(g)).toBe("—");
    expect(gaugePosition(g).value).toBeNull();
  });

  it("places the gauge marker within bounds", () => {
    expect(gaugePosition(gate("%", "AT_LEAST", 98, 50, -48)).value).toBe(0);
    expect(gaugePosition(gate("ms", "AT_MOST", 500, 2500, -2000)).value).toBe(1);
    expect(gaugePosition(gate("%", "AT_LEAST", 98, 99, 1)).threshold).toBeCloseTo(0.8);
  });
});
