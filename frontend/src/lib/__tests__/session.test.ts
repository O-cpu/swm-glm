import { describe, expect, it } from "vitest";
import { safeReturnTo } from "@/api/session";

describe("safeReturnTo", () => {
  it("allows safe same-site relative paths", () => {
    expect(safeReturnTo("/")).toBe("/");
    expect(safeReturnTo("/verbrauch")).toBe("/verbrauch");
    expect(safeReturnTo("/verbrauch?year=2026")).toBe("/verbrauch?year=2026");
    expect(safeReturnTo("/verbrauch?month=2026-11")).toBe("/verbrauch?month=2026-11");
    expect(safeReturnTo("/rechnungen")).toBe("/rechnungen");
  });

  it("rejects protocol-relative URLs, external URLs, schemes, and login loops", () => {
    expect(safeReturnTo(undefined)).toBe("/");
    expect(safeReturnTo("")).toBe("/");
    expect(safeReturnTo("//evil.example")).toBe("/");
    expect(safeReturnTo("//evil.example/path")).toBe("/");
    expect(safeReturnTo("https://evil.example")).toBe("/");
    expect(safeReturnTo("http://evil.example/verbrauch")).toBe("/");
    expect(safeReturnTo("javascript:alert(1)")).toBe("/");
    expect(safeReturnTo("/\\evil.example")).toBe("/");
    expect(safeReturnTo("/login")).toBe("/");
    expect(safeReturnTo("/login?returnTo=/profil")).toBe("/");
  });
});
