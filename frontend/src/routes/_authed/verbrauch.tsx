import { useState } from "react";
import { createFileRoute, Link, useNavigate } from "@tanstack/react-router";
import { useGetAccount, useGetConsumptionMonth, useListConsumptionYears } from "@/api/generated/endpoints";
import type { MonthAggregateItem, PeriodAggregateResponse, YearAggregateItem } from "@/api/generated/model";
import PageHeader from "@/components/PageHeader";
import UsageDrillChart, { type UsageRow } from "@/components/verbrauch/UsageDrillChart";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";
import {
  dayOfMonth,
  formatCt,
  formatDate,
  formatEur,
  formatKwh,
  formatMonthLong,
  formatMonthShortName,
  formatNumber,
} from "@/lib/format";
import { validateVerbrauchSearch } from "@/lib/verbrauchSearch";

export const Route = createFileRoute("/_authed/verbrauch")({
  validateSearch: validateVerbrauchSearch,
  component: VerbrauchPage,
});

type Scope =
  | { kind: "years" }
  | { kind: "months"; year: YearAggregateItem }
  | { kind: "days"; year: YearAggregateItem; month: MonthAggregateItem };

function Stat({
  label,
  value,
  accent = "text-foreground",
  dot,
  hint,
}: {
  label: string;
  value: string;
  accent?: string;
  dot?: string;
  hint?: string;
}) {
  return (
    <div>
      <p className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
        {dot ? <span className={`h-2 w-2 rounded-full ${dot}`} /> : null}
        {label}
      </p>
      <p className={`mt-1 text-[16px] font-semibold tracking-tight tnum ${accent}`}>{value}</p>
      {hint ? <p className="mt-0.5 text-[11px] text-muted-foreground">{hint}</p> : null}
    </div>
  );
}

function scopeHintFor(scope: Scope, agg: PeriodAggregateResponse, isDaySelected: boolean): string | null {
  if (isDaySelected) {
    return "Nur Arbeitspreis. Der Grundpreis wird mit der Monatsrechnung berechnet.";
  }
  if (scope.kind === "days") {
    if (agg.invoiced && agg.invoiceNumber) {
      return `Entspricht Rechnung ${agg.invoiceNumber}.`;
    }
    if (agg.complete && !agg.invoiced && agg.invoiceExpectedOn) {
      return `Monat vollständig, Rechnung folgt am ${formatDate(agg.invoiceExpectedOn)}.`;
    }
    if (agg.provisional && agg.invoiceExpectedOn) {
      return `Vorläufig, Rechnung folgt am ${formatDate(agg.invoiceExpectedOn)}.`;
    }
    return null;
  }
  if (scope.kind === "months") {
    return agg.provisional
      ? "Summe der Monate. Der laufende Monat ist vorläufig."
      : "Summe der abgeschlossenen Monate.";
  }
  return null;
}

function VerbrauchPage() {
  const { year: yearParam, month: monthParam } = Route.useSearch();
  const navigate = useNavigate();
  const [selectedDay, setSelectedDay] = useState<string | null>(null);
  useDocumentTitle("Verbrauch");

  const yearsQuery = useListConsumptionYears();
  const accountQuery = useGetAccount();

  const years = yearsQuery.data?.years ?? [];

  const scope: Scope = (() => {
    if (monthParam) {
      for (const yearItem of years) {
        const monthItem = yearItem.months.find((m) => m.yearMonth === monthParam);
        if (monthItem) return { kind: "days", year: yearItem, month: monthItem };
      }
    }
    if (yearParam) {
      const yearItem = years.find((y) => String(y.year) === yearParam);
      if (yearItem) return { kind: "months", year: yearItem };
    }
    return { kind: "years" };
  })();

  const activeMonthKey = scope.kind === "days" ? scope.month.yearMonth : null;
  const monthDetailQuery = useGetConsumptionMonth(activeMonthKey ?? "", {
    query: { enabled: activeMonthKey !== null },
  });

  if (yearsQuery.isPending) {
    return (
      <div className="space-y-5">
        <div className="h-20 animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        <div className="h-[360px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        <div className="h-[220px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
      </div>
    );
  }

  if (yearsQuery.isError || !yearsQuery.data) {
    return (
      <section className="rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70">
        <h1 className="font-heading text-xl font-semibold tracking-tight">Verbrauchsdaten nicht verfügbar</h1>
        <p className="mt-2 text-[13px] text-muted-foreground">Bitte versuchen Sie es erneut.</p>
        <button
          type="button"
          onClick={() => void yearsQuery.refetch()}
          className="mt-4 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Erneut versuchen
        </button>
      </section>
    );
  }

  // Selection only applies to the month it was made in.
  const activeDay =
    scope.kind === "days" && selectedDay && selectedDay.startsWith(`${scope.month.yearMonth}-`) ? selectedDay : null;
  const dayItem = activeDay ? monthDetailQuery.data?.days.find((d) => d.date === activeDay) : undefined;

  const rows: UsageRow[] = (() => {
    if (scope.kind === "years") {
      return years.map((y) => ({
        key: String(y.year),
        label: String(y.year),
        title: `Jahr ${y.year}`,
        gridKwh: Number(y.aggregate.gridKwh),
        pvKwh: Number(y.aggregate.pvKwh),
        aggregate: y.aggregate,
      }));
    }
    if (scope.kind === "months") {
      return scope.year.months.map((m) => ({
        key: m.yearMonth,
        label: formatMonthShortName(m.yearMonth),
        title: formatMonthLong(m.yearMonth),
        gridKwh: Number(m.aggregate.gridKwh),
        pvKwh: Number(m.aggregate.pvKwh),
        aggregate: m.aggregate,
      }));
    }
    return (monthDetailQuery.data?.days ?? []).map((d) => ({
      key: d.date,
      label: String(dayOfMonth(d.date)),
      title: formatDate(d.date),
      gridKwh: Number(d.aggregate.gridKwh),
      pvKwh: Number(d.aggregate.pvKwh),
      aggregate: d.aggregate,
    }));
  })();

  const handleSelect = (row: UsageRow) => {
    if (scope.kind === "years") {
      void navigate({ to: "/verbrauch", search: { year: row.key } });
    } else if (scope.kind === "months") {
      setSelectedDay(null);
      void navigate({ to: "/verbrauch", search: { month: row.key } });
    } else {
      setSelectedDay(row.key);
    }
  };

  const chartTitle =
    scope.kind === "years"
      ? "Verbrauch nach Jahren"
      : scope.kind === "months"
        ? `Monate ${scope.year.year}`
        : `Tage im ${formatMonthLong(scope.month.yearMonth)}`;

  const activeAggregate: PeriodAggregateResponse | null = dayItem
    ? dayItem.aggregate
    : scope.kind === "days"
      ? (monthDetailQuery.data?.aggregate ?? scope.month.aggregate)
      : scope.kind === "months"
        ? scope.year.aggregate
        : null;

  const summaryTitle = dayItem
    ? formatDate(dayItem.date)
    : scope.kind === "days"
      ? formatMonthLong(scope.month.yearMonth)
      : scope.kind === "months"
        ? `Jahr ${scope.year.year}`
        : "Jahresübersicht";

  const summaryHint = activeAggregate ? scopeHintFor(scope, activeAggregate, Boolean(dayItem)) : null;
  const pvShareNum = activeAggregate ? Number(activeAggregate.pvSharePercent) : 0;

  const meter = accountQuery.data?.meter;

  return (
    <div className="animate-rise-in space-y-5">
      <PageHeader
        eyebrow="Verbrauch"
        title="Ihr Verbrauch im Detail"
        description="Klicken Sie auf einen Balken, um in den Verbrauch des Zeitraums zu gehen: Jahr, Monat, dann Tag."
      />

      <nav aria-label="Zeitraum" className="flex flex-wrap items-center gap-2 text-[12px]">
        <Link
          to="/verbrauch"
          className={
            "rounded-full px-3.5 py-1.5 font-medium transition-colors " +
            (scope.kind === "years"
              ? "bg-primary text-primary-foreground"
              : "bg-card text-muted-foreground ring-1 ring-border/70 hover:text-foreground")
          }
        >
          Alle Jahre
        </Link>
        {scope.kind !== "years" ? (
          <Link
            to="/verbrauch"
            search={{ year: String(scope.year.year) }}
            className={
              "rounded-full px-3.5 py-1.5 font-medium transition-colors " +
              (scope.kind === "months"
                ? "bg-primary text-primary-foreground"
                : "bg-card text-muted-foreground ring-1 ring-border/70 hover:text-foreground")
            }
          >
            {scope.year.year}
          </Link>
        ) : null}
        {scope.kind === "days" ? (
          <span className="rounded-full bg-primary px-3.5 py-1.5 font-medium text-primary-foreground">
            {formatMonthLong(scope.month.yearMonth)}
          </span>
        ) : null}
      </nav>

      <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="font-heading text-[17px] font-semibold tracking-tight">{chartTitle}</h2>
            <p className="mt-1 text-[12px] text-muted-foreground">
              {scope.kind === "days"
                ? "Klicken Sie auf einen Tag, um seine Werte unten anzuzeigen."
                : "Netzstrom (dunkel) und Solarstrom vom Dach."}
            </p>
          </div>
          <div className="flex items-center gap-3 text-[11px] text-muted-foreground">
            <span className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-full bg-grid-ink" />
              Netz
            </span>
            <span className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-full bg-solar" />
              Solar
            </span>
          </div>
        </div>

        <div className="mt-5">
          {scope.kind === "days" && monthDetailQuery.isPending ? (
            <div className="h-[280px] animate-pulse rounded-2xl bg-secondary/50" />
          ) : (
            <UsageDrillChart rows={rows} selectedKey={activeDay} onSelect={handleSelect} />
          )}
        </div>

        {scope.kind === "years" ? (
          <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-border/60 pt-4">
            <span className="text-[11px] text-muted-foreground">Jahr auswählen:</span>
            {years.map((y) => (
              <button
                key={y.year}
                type="button"
                onClick={() => void navigate({ to: "/verbrauch", search: { year: String(y.year) } })}
                className="rounded-full bg-secondary px-3 py-1 text-[12px] font-medium text-primary transition-colors hover:bg-primary hover:text-primary-foreground tnum"
              >
                {y.year}
              </button>
            ))}
          </div>
        ) : null}

        {scope.kind === "months" ? (
          <div className="mt-4 flex flex-wrap items-center gap-1.5 border-t border-border/60 pt-4">
            <span className="mr-1 text-[11px] text-muted-foreground">Monat auswählen:</span>
            {scope.year.months.map((m) => (
              <button
                key={m.yearMonth}
                type="button"
                aria-label={formatMonthLong(m.yearMonth)}
                onClick={() => {
                  setSelectedDay(null);
                  void navigate({ to: "/verbrauch", search: { month: m.yearMonth } });
                }}
                className="rounded-full bg-secondary px-2.5 py-1 text-[11.5px] font-medium text-primary transition-colors hover:bg-primary hover:text-primary-foreground"
              >
                {formatMonthShortName(m.yearMonth)}
              </button>
            ))}
          </div>
        ) : null}
      </section>

      {scope.kind === "years" ? (
        <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
          <h2 className="font-heading text-[17px] font-semibold tracking-tight">{summaryTitle}</h2>
          <p className="mt-1 text-[12px] text-muted-foreground">
            Wählen Sie ein Jahr aus, um die einzelnen Monate und Tage anzusehen.
          </p>
          <div className="mt-5 divide-y divide-border/70">
            {years.map((y) => (
              <button
                key={y.year}
                type="button"
                onClick={() => void navigate({ to: "/verbrauch", search: { year: String(y.year) } })}
                className="grid w-full grid-cols-2 gap-3 py-4 text-left transition-colors hover:bg-secondary/40 sm:grid-cols-5 sm:items-center sm:px-2"
              >
                <div>
                  <p className="text-[14px] font-semibold text-foreground tnum">Jahr {y.year}</p>
                  <p className="text-[11px] text-muted-foreground">
                    {y.aggregate.provisional ? "Laufendes Jahr (vorläufig)" : "Abgeschlossenes Jahr"}
                  </p>
                </div>
                <Stat label="Verbrauch" value={formatKwh(y.aggregate.consumptionKwh, 2)} />
                <Stat
                  label="Solarstrom"
                  value={formatKwh(y.aggregate.pvKwh, 2)}
                  accent="text-solar"
                  hint={`${formatNumber(y.aggregate.pvSharePercent, 1)} % Anteil`}
                />
                <Stat
                  label={y.aggregate.invoiced ? "Rechnung" : "Kosten"}
                  value={formatEur(y.aggregate.totalCostGross)}
                />
                <Stat label="Ersparnis" value={formatEur(y.aggregate.savingsGross)} accent="text-positive" />
              </button>
            ))}
          </div>
        </section>
      ) : activeAggregate ? (
        <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h2 className="font-heading text-[17px] font-semibold tracking-tight">{summaryTitle}</h2>
            <p className="text-[12px] text-muted-foreground tnum">
              {formatNumber(activeAggregate.pvSharePercent, 1)} % Solaranteil
            </p>
          </div>

          {summaryHint ? (
            <p className="mt-2 rounded-2xl bg-secondary/70 px-3.5 py-2 text-[12px] text-secondary-foreground">
              {summaryHint}
            </p>
          ) : null}

          {/* Spec 7.3: the day shows its own rounded energy amount, so the page must say that it
              is not what the monthly invoice is made of. */}
          {dayItem ? (
            <p className="mt-1.5 text-[11.5px] leading-relaxed text-muted-foreground">
              Tagesbeträge sind für sich gerundet. Die Monatsrechnung wird aus dem Verbrauch des ganzen Monats
              berechnet, nicht aus der Summe der Tagesbeträge.
            </p>
          ) : null}

          <div className="mt-5 grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Stat label="Verbrauch gesamt" value={formatKwh(activeAggregate.consumptionKwh, 2)} />
            <Stat label="Effektiver Preis" value={formatCt(activeAggregate.effectivePriceGrossCt, 2)} />
            <Stat label="Solarstrom" value={formatKwh(activeAggregate.pvKwh, 2)} accent="text-solar" dot="bg-solar" />
            <Stat
              label="Netzstrom"
              value={formatKwh(activeAggregate.gridKwh, 2)}
              accent="text-grid-ink"
              dot="bg-grid-ink"
            />
          </div>

          <div className="mt-5 grid grid-cols-2 gap-4 border-t border-border/70 pt-5 sm:grid-cols-4">
            <Stat
              label={activeAggregate.invoiced ? "Rechnung" : "Kosten"}
              value={formatEur(activeAggregate.totalCostGross)}
            />
            <Stat label="Ersparnis" value={formatEur(activeAggregate.savingsGross)} accent="text-positive" />
            <Stat label="CO₂ vermieden (Schätzung)" value={`${formatNumber(activeAggregate.co2Kg, 1)} kg`} />
          </div>

          <div className="mt-5 flex h-2.5 w-full overflow-hidden rounded-full bg-secondary">
            <div className="h-full bg-solar" style={{ width: `${Math.min(100, Math.max(0, pvShareNum))}%` }} />
            <div className="h-full flex-1 bg-grid-ink" />
          </div>
        </section>
      ) : null}

      <section className="max-w-md rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
        <h2 className="font-heading text-[17px] font-semibold tracking-tight">Zählerstand</h2>
        <p className="mt-4 font-heading text-[30px] font-semibold leading-none tracking-tight tnum">
          {meter?.lastReadingKwh ? formatNumber(meter.lastReadingKwh, 2) : "—"}
        </p>
        <p className="mt-1 text-[12px] text-muted-foreground">kWh</p>
        <div className="mt-5 space-y-2 text-[12px] text-muted-foreground">
          <p className="flex items-center justify-between gap-2">
            <span>Zuletzt aktualisiert</span>
            <span className="font-medium text-foreground tnum">
              {meter?.lastReadingDate ? formatDate(meter.lastReadingDate) : "—"}
            </span>
          </p>
          <p className="flex items-center justify-between gap-2">
            <span>Zählernummer</span>
            <span className="font-medium text-foreground tnum">{meter?.meterNumber ?? "—"}</span>
          </p>
          <p className="flex items-center justify-between gap-2">
            <span>Marktlokations-ID (fiktiv)</span>
            <span className="font-medium text-foreground tnum">{meter?.maloId ?? "—"}</span>
          </p>
          <p className="flex items-center justify-between gap-2">
            <span>Übermittlung</span>
            <span className="font-medium text-foreground">automatisch</span>
          </p>
        </div>
        <p className="mt-4 rounded-2xl bg-secondary/70 px-3.5 py-2.5 text-[11px] leading-relaxed text-muted-foreground">
          Ihr Zähler übermittelt den Stand automatisch. Eine manuelle Ablesung ist nicht nötig.
        </p>
      </section>
    </div>
  );
}
