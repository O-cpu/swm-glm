import { describe, expect, it } from "vitest";
import { validateVerbrauchSearch } from "@/lib/verbrauchSearch";

describe("validateVerbrauchSearch", () => {
  it("accepts both numeric and string years as delivered by TanStack Router", () => {
    expect(validateVerbrauchSearch({ year: 2026 })).toEqual({ year: "2026", month: undefined });
    expect(validateVerbrauchSearch({ year: "2025" })).toEqual({ year: "2025", month: undefined });
  });

  it("accepts valid YYYY-MM months", () => {
    expect(validateVerbrauchSearch({ month: "2026-11" })).toEqual({ year: undefined, month: "2026-11" });
    expect(validateVerbrauchSearch({ month: "2025-01" })).toEqual({ year: undefined, month: "2025-01" });
    expect(validateVerbrauchSearch({ month: "2026-12" })).toEqual({ year: undefined, month: "2026-12" });
  });

  it("falls back to undefined for invalid years or months", () => {
    expect(validateVerbrauchSearch({ year: "26" })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({ year: "abc" })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({ month: "2026-00" })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({ month: "2026-13" })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({ month: "2026-1" })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({ month: 202611 })).toEqual({ year: undefined, month: undefined });
    expect(validateVerbrauchSearch({})).toEqual({ year: undefined, month: undefined });
  });
});
