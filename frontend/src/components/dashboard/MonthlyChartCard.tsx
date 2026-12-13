import { useNavigate } from "@tanstack/react-router";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis, type TooltipProps } from "recharts";
import type { MonthAggregateItem } from "@/api/generated/model";
import { formatCt, formatEur, formatKwh, formatMonthLong, formatMonthShortWithYear } from "@/lib/format";

interface ChartBarRow {
  yearMonth: string;
  shortLabel: string;
  longLabel: string;
  gridKwh: number;
  pvKwh: number;
  consumptionKwh: string;
  pvKwhStr: string;
  gridKwhStr: string;
  effectivePriceGrossCt: string;
  totalCostGross: string;
  savingsGross: string;
  invoiced: boolean;
}

function Row({ label, value, tone }: { label: string; value: string; tone?: string }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <span>{label}</span>
      <span className={`font-medium tnum ${tone ?? "text-foreground"}`}>{value}</span>
    </div>
  );
}

function MonthlyTooltip({ active, payload }: TooltipProps<number, string>) {
  if (!active || !payload?.length) return null;
  const row = payload[0].payload as ChartBarRow;

  return (
    <div className="min-w-[232px] rounded-2xl border border-border bg-card p-3.5 shadow-lift">
      <p className="text-[13px] font-semibold tracking-tight">{row.longLabel}</p>
      <div className="mt-2 space-y-1 text-[11.5px] text-muted-foreground">
        <Row label="Verbrauch" value={formatKwh(row.consumptionKwh, 2)} />
        <Row label="Solarstrom" value={formatKwh(row.pvKwhStr, 2)} />
        <Row label="Netzstrom" value={formatKwh(row.gridKwhStr, 2)} />
        <Row label="Effektiver Preis" value={formatCt(row.effectivePriceGrossCt, 2)} />
        <Row label={row.invoiced ? "Rechnung" : "Kosten"} value={formatEur(row.totalCostGross)} />
      </div>
      <p className="mt-2 border-t border-border pt-2 text-[11.5px] font-semibold text-positive tnum">
        Ersparnis: {formatEur(row.savingsGross)}
      </p>
    </div>
  );
}

export default function MonthlyChartCard({ months }: { months: MonthAggregateItem[] }) {
  const navigate = useNavigate();

  const rows: ChartBarRow[] = months.map((m) => ({
    yearMonth: m.yearMonth,
    shortLabel: formatMonthShortWithYear(m.yearMonth),
    longLabel: formatMonthLong(m.yearMonth),
    gridKwh: Number(m.aggregate.gridKwh),
    pvKwh: Number(m.aggregate.pvKwh),
    consumptionKwh: m.aggregate.consumptionKwh,
    pvKwhStr: m.aggregate.pvKwh,
    gridKwhStr: m.aggregate.gridKwh,
    effectivePriceGrossCt: m.aggregate.effectivePriceGrossCt,
    totalCostGross: m.aggregate.totalCostGross,
    savingsGross: m.aggregate.savingsGross,
    invoiced: m.aggregate.invoiced,
  }));

  const openMonth = (index: number) => {
    const row = rows[index];
    if (row) void navigate({ to: "/verbrauch", search: { month: row.yearMonth } });
  };

  return (
    <section className="h-full rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-heading text-[17px] font-semibold tracking-tight">Letzte 12 Monate</h2>
          <p className="mt-1 text-[12px] text-muted-foreground">Vollständige Monate: Netz- und Solarstrom</p>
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

      <div className="mt-5 h-[260px] w-full">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={rows} margin={{ top: 8, right: 4, left: -18, bottom: 0 }}>
            <CartesianGrid vertical={false} stroke="hsl(var(--border))" strokeDasharray="3 4" />
            <XAxis
              dataKey="shortLabel"
              tickLine={false}
              axisLine={false}
              tick={{ fontSize: 10.5, fill: "hsl(var(--muted-foreground))" }}
              dy={6}
            />
            <YAxis
              tickLine={false}
              axisLine={false}
              tick={{ fontSize: 10.5, fill: "hsl(var(--muted-foreground))" }}
              width={48}
            />
            <Tooltip content={<MonthlyTooltip />} cursor={{ fill: "hsl(var(--secondary))" }} />
            <Bar
              dataKey="gridKwh"
              stackId="a"
              fill="hsl(var(--grid-ink))"
              barSize={18}
              radius={[0, 0, 3, 3]}
              className="cursor-pointer"
              onClick={(_data: unknown, index: number) => openMonth(index)}
            />
            <Bar
              dataKey="pvKwh"
              stackId="a"
              fill="hsl(var(--solar))"
              barSize={18}
              radius={[3, 3, 0, 0]}
              className="cursor-pointer"
              onClick={(_data: unknown, index: number) => openMonth(index)}
            />
          </BarChart>
        </ResponsiveContainer>
      </div>
      <p className="mt-3 text-[11px] text-muted-foreground">
        Klicken Sie auf einen Monat, um die Details im Verbrauch zu sehen.
      </p>
    </section>
  );
}
