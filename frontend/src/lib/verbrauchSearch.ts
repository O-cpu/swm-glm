export interface VerbrauchSearch {
  year?: string;
  month?: string;
}

/**
 * TanStack Router parses URL search params as JSON, so "2026" may arrive as a number.
 * Accept both number and string, and fall back to undefined for invalid formats.
 */
export function validateVerbrauchSearch(search: Record<string, unknown>): VerbrauchSearch {
  const yearRaw = search.year === undefined || search.year === null ? "" : String(search.year);
  const monthRaw = search.month === undefined || search.month === null ? "" : String(search.month);

  let month: string | undefined;
  if (/^\d{4}-\d{2}$/.test(monthRaw)) {
    const monthNum = Number(monthRaw.slice(5, 7));
    if (monthNum >= 1 && monthNum <= 12) {
      month = monthRaw;
    }
  }

  return {
    year: /^\d{4}$/.test(yearRaw) ? yearRaw : undefined,
    month,
  };
}
