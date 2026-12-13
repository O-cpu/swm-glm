import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
  type TooltipProps,
} from "recharts";
import type { PeriodAggregateResponse } from "@/api/generated/model";
import { formatCt, formatEur, formatKwh } from "@/lib/format";

/** One bar of the drill-down chart: a year, a month, or a day. */
export interface UsageRow {
  key: string;
  label: string;
  title: string;
  gridKwh: number;
  pvKwh: number;
  aggregate: PeriodAggregateResponse;
}

function Row({ label, value, tone }: { label: string; value: string; tone?: string }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <span className={`flex items-center gap-1.5 ${tone ?? ""}`}>
        {tone ? <span className="h-2 w-2 rounded-full bg-current" /> : null}
        {label}
      </span>
      <span className={`font-medium tnum ${tone ?? "text-foreground"}`}>{value}</span>
    </div>
  );
}

function UsageTooltip({ active, payload }: TooltipProps<number, string>) {
  if (!active || !payload?.length) return null;
  const row = payload[0].payload as UsageRow;
  const agg = row.aggregate;

  return (
    <div className="min-w-[232px] rounded-2xl border border-border bg-card p-3.5 shadow-lift">
      <p className="text-[13px] font-semibold tracking-tight">{row.title}</p>
      <div className="mt-2 space-y-1 text-[11.5px] text-muted-foreground">
        <Row label="Verbrauch" value={formatKwh(agg.consumptionKwh, 2)} />
        <Row label="Solarstrom" value={formatKwh(agg.pvKwh, 2)} tone="text-solar" />
        <Row label="Netzstrom" value={formatKwh(agg.gridKwh, 2)} tone="text-grid-ink" />
        <Row label="Effektiver Preis" value={formatCt(agg.effectivePriceGrossCt, 2)} />
      </div>
      <div className="mt-2 space-y-1 border-t border-border pt-2 text-[11.5px] text-muted-foreground">
        <Row label={agg.invoiced ? "Rechnung" : "Kosten"} value={formatEur(agg.totalCostGross)} />
        <Row label="Ersparnis" value={formatEur(agg.savingsGross)} tone="text-positive" />
      </div>
    </div>
  );
}

interface UsageDrillChartProps {
  rows: UsageRow[];
  selectedKey?: string | null;
  onSelect: (row: UsageRow) => void;
}

export default function UsageDrillChart({ rows, selectedKey, onSelect }: UsageDrillChartProps) {
  return (
    <div className="h-[280px] w-full">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={rows} margin={{ top: 8, right: 4, left: -18, bottom: 0 }}>
          <CartesianGrid vertical={false} stroke="hsl(var(--border))" strokeDasharray="3 4" />
          <XAxis
            dataKey="label"
            tickLine={false}
            axisLine={false}
            tick={{ fontSize: 10.5, fill: "hsl(var(--muted-foreground))" }}
            dy={6}
            interval={0}
          />
          <YAxis
            tickLine={false}
            axisLine={false}
            tick={{ fontSize: 10.5, fill: "hsl(var(--muted-foreground))" }}
            width={48}
          />
          <Tooltip content={<UsageTooltip />} cursor={{ fill: "hsl(var(--secondary))" }} />
          <Bar
            dataKey="gridKwh"
            stackId="a"
            fill="hsl(var(--grid-ink))"
            barSize={rows.length > 12 ? 10 : 22}
            className="cursor-pointer"
            onClick={(_data: unknown, index: number) => {
              const row = rows[index];
              if (row) onSelect(row);
            }}
          >
            {rows.map((row) => (
              <Cell key={row.key} fillOpacity={selectedKey && selectedKey !== row.key ? 0.35 : 1} />
            ))}
          </Bar>
          <Bar
            dataKey="pvKwh"
            stackId="a"
            fill="hsl(var(--solar))"
            barSize={rows.length > 12 ? 10 : 22}
            radius={[3, 3, 0, 0]}
            className="cursor-pointer"
            onClick={(_data: unknown, index: number) => {
              const row = rows[index];
              if (row) onSelect(row);
            }}
          >
            {rows.map((row) => (
              <Cell key={row.key} fillOpacity={selectedKey && selectedKey !== row.key ? 0.35 : 1} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
