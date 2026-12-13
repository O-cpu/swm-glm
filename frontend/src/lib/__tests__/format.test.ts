import { describe, expect, it } from "vitest";
import {
  dayOfMonth,
  formatCt,
  formatDate,
  formatEur,
  formatIbanSpaced,
  formatInvoiceStatus,
  formatKwh,
  formatMonthLong,
  formatMonthShortName,
  formatMonthShortWithYear,
  formatNoticePeriod,
  formatNumber,
  formatShortDate,
} from "@/lib/format";

/** Normalize NBSP/narrow-NBSP inserted by Intl.NumberFormat to plain ASCII spaces for stable assertions. */
const norm = (value: string) => value.replace(/\s+/g, " ");

describe("format helpers (de-DE)", () => {
  it("formats euro amounts with German grouping and comma", () => {
    expect(norm(formatEur("97.37"))).toBe("97,37 €");
    expect(norm(formatEur("0.00"))).toBe("0,00 €");
    expect(norm(formatEur("1051.99"))).toBe("1.051,99 €");
    expect(norm(formatEur(11.25))).toBe("11,25 €");
  });

  it("formats kWh values with default 2 decimals and 0-decimal half-up rounding for KPI hints", () => {
    expect(formatKwh("15048.24")).toBe("15.048,24 kWh");
    expect(formatKwh("85.66")).toBe("85,66 kWh");
    // Section 14.4: 1252.59 rounds half-up to 0 decimals -> "1.253 kWh"
    expect(formatKwh("1252.59", 0)).toBe("1.253 kWh");
  });

  it("formats ct/kWh prices and plain numbers", () => {
    expect(formatCt("34.27")).toBe("34,27 ct/kWh");
    expect(formatCt("38.75")).toBe("38,75 ct/kWh");
    expect(formatNumber("2.3", 1)).toBe("2,3");
    expect(formatNumber("31.9", 1)).toBe("31,9");
  });

  it("formats ISO dates and months in German UTC calendar arithmetic", () => {
    expect(formatDate("2026-12-11")).toBe("11.12.2026");
    expect(formatDate("2025-01-01")).toBe("01.01.2025");
    expect(formatShortDate("2026-12-10")).toBe("10.12.");
    expect(formatMonthLong("2026-11")).toBe("November 2026");
    expect(formatMonthLong("2026-03")).toBe("März 2026");
    expect(formatMonthShortWithYear("2026-11")).toBe("Nov 26");
    expect(formatMonthShortName("2026-11")).toBe("Nov");
    expect(dayOfMonth("2026-12-05")).toBe(5);
  });

  it("maps invoice statuses, notice periods, and spaces IBANs", () => {
    expect(formatInvoiceStatus("OPEN")).toBe("Offen");
    expect(formatInvoiceStatus("DIRECT_DEBIT_ANNOUNCED")).toBe("Lastschrift angekündigt");
    expect(formatInvoiceStatus("PAID")).toBe("Bezahlt");
    expect(formatNoticePeriod("ONE_MONTH_TO_MONTH_END")).toBe("1 Monat zum Monatsende");
    expect(formatIbanSpaced("DE89370400440532013000")).toBe("DE89 3704 0044 0532 0130 00");
  });
});
