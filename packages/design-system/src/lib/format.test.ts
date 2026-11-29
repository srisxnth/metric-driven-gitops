import { describe, expect, it } from "vitest";
import { DASH, fmtDuration, fmtPercent, imageTag, shortSha } from "./format";

describe("format", () => {
  it("renders missing values as a dash, never 0 or NaN", () => {
    expect(fmtPercent(null)).toBe(DASH);
    expect(fmtPercent(Number.NaN)).toBe(DASH);
    expect(fmtDuration(undefined)).toBe(DASH);
  });
  it("formats durations at the right scale", () => {
    expect(fmtDuration(12.4)).toBe("12.4 min");
    expect(fmtDuration(0.5)).toBe("30s");
    expect(fmtDuration(108)).toBe("1.8 h");
  });
  it("extracts image tags and digests", () => {
    expect(imageTag("ghcr.io/o/cloudcart-backend:v1.2.0")).toBe("v1.2.0");
    expect(imageTag("localhost:5000/app")).toBe("latest");
    expect(imageTag("ghcr.io/o/app@sha256:abcdef0123456789")).toBe("sha256:abcdef012345");
    expect(shortSha("a82fc31e4b7d")).toBe("a82fc31");
  });
});
