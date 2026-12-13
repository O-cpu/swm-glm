// German number, currency, and date formatting (de-DE).
// API decimal strings are parsed with Number only at this formatting boundary.

import type { InvoiceStatus, NoticePeriod } from "@/api/generated/model";

const eurFormatter = new Intl.NumberFormat("de-DE", {
  style: "currency",
  currency: "EUR",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const MONTH_NAMES_LONG = [
  "Januar",
  "Februar",
  "März",
  "April",
  "Mai",
  "Juni",
  "Juli",
  "August",
  "September",
  "Oktober",
  "November",
  "Dezember",
];

const MONTH_NAMES_SHORT = ["Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"];

function toNumber(value: number | string | null | undefined): number {
  const n = Number(value ?? 0);
  return Number.isFinite(n) ? n : 0;
}

export function formatEur(value: number | string | null | undefined): string {
  return eurFormatter.format(toNumber(value));
}

export function formatNumber(value: number | string | null | undefined, digits = 1): string {
  return new Intl.NumberFormat("de-DE", {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  }).format(toNumber(value));
}

export function formatKwh(value: number | string | null | undefined, digits = 2): string {
  return `${formatNumber(value, digits)} kWh`;
}

export function formatCt(value: number | string | null | undefined, digits = 2): string {
  return `${formatNumber(value, digits)} ct/kWh`;
}

export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat("de-DE", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${iso}T00:00:00Z`));
}

export function formatShortDate(iso: string): string {
  return new Intl.DateTimeFormat("de-DE", {
    day: "2-digit",
    month: "2-digit",
    timeZone: "UTC",
  }).format(new Date(`${iso}T00:00:00Z`));
}

export function formatMonthLong(yearMonth: string): string {
  const [yearStr, monthStr] = yearMonth.split("-");
  const monthIdx = Number(monthStr) - 1;
  const monthName = MONTH_NAMES_LONG[monthIdx] ?? yearMonth;
  return `${monthName} ${yearStr}`;
}

export function formatMonthShortWithYear(yearMonth: string): string {
  const [yearStr, monthStr] = yearMonth.split("-");
  const monthIdx = Number(monthStr) - 1;
  const monthName = MONTH_NAMES_SHORT[monthIdx] ?? yearMonth;
  return `${monthName} ${yearStr.slice(-2)}`;
}

export function formatMonthShortName(yearMonth: string): string {
  const [, monthStr] = yearMonth.split("-");
  const monthIdx = Number(monthStr) - 1;
  return MONTH_NAMES_SHORT[monthIdx] ?? yearMonth;
}

export function dayOfMonth(isoDate: string): number {
  return Number(isoDate.slice(8, 10));
}

export function formatInvoiceStatus(status: InvoiceStatus): string {
  switch (status) {
    case "OPEN":
      return "Offen";
    case "DIRECT_DEBIT_ANNOUNCED":
      return "Lastschrift angekündigt";
    case "PAID":
      return "Bezahlt";
  }
}

export function formatNoticePeriod(noticePeriod: NoticePeriod): string {
  switch (noticePeriod) {
    case "ONE_MONTH_TO_MONTH_END":
      return "1 Monat zum Monatsende";
  }
}

export function formatIbanSpaced(iban: string): string {
  const cleaned = iban.replace(/\s+/g, "").toUpperCase();
  return cleaned.replace(/(.{4})(?=.)/g, "$1 ");
}
