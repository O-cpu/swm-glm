import { useNavigate } from "@tanstack/react-router";
import { Area, AreaChart, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, type TooltipProps } from "recharts";
import { Leaf, Sun } from "lucide-react";
import type { MonthAggregateItem, RecentPvPoint } from "@/api/generated/model";
import { formatEur, formatKwh, formatMonthLong, formatNumber, formatShortDate } from "@/lib/format";

interface DonutRow {
  name: string;
  value: number;
  color: string;
}

interface DailyPvRow {
  date: string;
  pvKwh: number;
}

function DonutTooltip({ active, payload }: TooltipProps<number, string>) {
  if (!active || !payload?.length) return null;
  const item = payload[0];
  return (
    <div className="rounded-xl bg-foreground px-3 py-2 text-[11px] text-background shadow-lift">
      <span className="font-medium">{item.name}</span>
      <span className="ml-2 tnum">{formatKwh(Number(item.value), 2)}</span>
    </div>
  );
}

function DailyTooltip({ active, payload }: TooltipProps<number, string>) {
  if (!active || !payload?.length) return null;
  const row = payload[0].payload as DailyPvRow;
  return (
    <div className="rounded-xl bg-foreground px-3 py-2 text-[11px] text-background shadow-lift">
      <span className="tnum">{formatShortDate(row.date)}</span>
      <span className="ml-2 tnum">{formatKwh(row.pvKwh, 2)}</span>
    </div>
  );
}

export default function SolarCard({
  currentMonth,
  recentPv,
}: {
  currentMonth: MonthAggregateItem;
  recentPv: RecentPvPoint[];
}) {
  const navigate = useNavigate();
  const agg = currentMonth.aggregate;
  const monthLabel = formatMonthLong(currentMonth.yearMonth);
  const pvKwh = Number(agg.pvKwh);
  const gridKwh = Number(agg.gridKwh);
  const hasDays = agg.days > 0;

  const chartData: DonutRow[] = hasDays
    ? [
        { name: "Solarstrom", value: pvKwh, color: "hsl(var(--solar))" },
        { name: "Netzstrom", value: gridKwh, color: "hsl(var(--grid-ink))" },
      ]
    : [{ name: "Keine Messwerte", value: 1, color: "hsl(var(--secondary))" }];

  const dailyRows: DailyPvRow[] = recentPv.map((p) => ({
    date: p.date,
    pvKwh: Number(p.pvKwh),
  }));

  const figures = [
    { label: "Vom Dach", value: formatKwh(agg.pvKwh, 2), accent: "text-primary" },
    { label: "Aus dem Netz", value: formatKwh(agg.gridKwh, 2), accent: "text-foreground" },
    { label: "Ersparnis", value: formatEur(agg.savingsGross), accent: "text-positive" },
  ];

  return (
    <section className="h-full rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 className="flex items-center gap-2 font-heading text-[17px] font-semibold tracking-tight">
            <Sun className="h-4 w-4 text-solar" strokeWidth={2.2} />
            Solarstrom vom Dach
          </h2>
          <p className="mt-1 flex flex-wrap items-center gap-2 text-[12px] text-muted-foreground">
            <span>Anteil am Verbrauch im {monthLabel}</span>
            {agg.provisional ? (
              <span className="rounded-full bg-warning/10 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-warning">
                Vorläufig
              </span>
            ) : null}
          </p>
        </div>
        <span className="rounded-full bg-secondary px-2.5 py-1 text-[11px] font-medium text-primary tnum">
          {formatKwh(agg.consumptionKwh, 2)}
        </span>
      </div>

      <div className="mt-5 grid gap-6 md:grid-cols-[190px_1fr] md:items-center">
        <button
          type="button"
          onClick={() => void navigate({ to: "/verbrauch" })}
          aria-label="Zum Verbrauch"
          className="relative mx-auto block h-[188px] w-[188px] rounded-full transition-transform duration-300 hover:scale-[1.02]"
        >
          <ResponsiveContainer width="100%" height="100%">
            <PieChart>
              <Pie
                data={chartData}
                dataKey="value"
                innerRadius={64}
                outerRadius={88}
                paddingAngle={hasDays ? 2 : 0}
                strokeWidth={0}
                startAngle={90}
                endAngle={-270}
              >
                {chartData.map((entry) => (
                  <Cell key={entry.name} fill={entry.color} />
                ))}
              </Pie>
              {hasDays ? <Tooltip content={<DonutTooltip />} /> : null}
            </PieChart>
          </ResponsiveContainer>
          <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
            <span className="font-heading text-[28px] font-semibold leading-none tracking-tight tnum">
              {hasDays ? `${formatNumber(agg.pvSharePercent, 1)} %` : "—"}
            </span>
            <span className="mt-1 text-[10px] font-medium uppercase tracking-[0.14em] text-muted-foreground">
              Solaranteil
            </span>
          </div>
        </button>

        <div className="grid grid-cols-3 gap-3 md:grid-cols-1 md:gap-2.5">
          {figures.map((item) => (
            <div key={item.label} className="md:flex md:items-baseline md:justify-between">
              <span className="block text-[11px] text-muted-foreground md:text-[12px]">{item.label}</span>
              <span
                className={`mt-0.5 block text-[15px] font-semibold tracking-tight tnum md:mt-0 md:text-[16px] ${item.accent}`}
              >
                {item.value}
              </span>
            </div>
          ))}
        </div>
      </div>

      <div className="mt-5 rounded-2xl bg-secondary/70 px-4 py-3">
        <p className="text-[12.5px] leading-relaxed text-secondary-foreground">
          {hasDays
            ? `Ersparnis gegenüber Grundversorgung im ${monthLabel}: ${formatEur(agg.savingsGross)}.`
            : "Noch keine Messwerte für den laufenden Monat."}
        </p>
        <p className="mt-1 flex items-center gap-1.5 text-[11px] text-muted-foreground">
          <Leaf className="h-3.5 w-3.5 text-positive" />
          <span className="tnum">≈ {formatNumber(agg.co2Kg, 1)} kg CO₂ vermieden</span>
          <span className="rounded-full bg-card px-1.5 py-0.5 text-[9.5px] font-medium uppercase tracking-wide text-muted-foreground">
            Schätzung
          </span>
        </p>
      </div>

      <div className="mt-4">
        <div className="flex items-center justify-between">
          <p className="text-[11px] font-medium text-muted-foreground">Solarstrom letzte 30 Tage</p>
        </div>
        <div className="mt-2 h-[72px]">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={dailyRows} margin={{ top: 4, right: 0, left: 0, bottom: 0 }}>
              <defs>
                <linearGradient id="pvFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="hsl(var(--solar))" stopOpacity={0.42} />
                  <stop offset="100%" stopColor="hsl(var(--solar))" stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <XAxis dataKey="date" hide />
              <Tooltip content={<DailyTooltip />} cursor={{ stroke: "hsl(var(--solar))" }} />
              <Area type="monotone" dataKey="pvKwh" stroke="hsl(var(--solar))" strokeWidth={2} fill="url(#pvFill)" />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </div>
    </section>
  );
}
