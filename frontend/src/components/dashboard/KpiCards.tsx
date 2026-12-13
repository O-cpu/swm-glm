import { Link } from "@tanstack/react-router";
import {
  Activity,
  ArrowDownRight,
  ArrowUpRight,
  CalendarClock,
  SunMedium,
  Wallet,
  type LucideIcon,
} from "lucide-react";
import type { DashboardResponse } from "@/api/generated/model";
import { formatDate, formatEur, formatKwh, formatNumber } from "@/lib/format";

interface Card {
  to: "/rechnungen" | "/profil" | "/verbrauch";
  label: string;
  icon: LucideIcon;
  value: string;
  hint: string;
  hintIcon?: LucideIcon;
  valueClass: string;
  hintClass: string;
}

export default function KpiCards({ dashboard }: { dashboard: DashboardResponse }) {
  const { openItems, nextCollection, currentMonth, dailyAverageDeltaPercent, year } = dashboard;

  const hasOpen = openItems.count > 0;
  const openHint =
    openItems.count === 0
      ? "Keine offenen Posten"
      : openItems.count === 1
        ? "1 offene Rechnung"
        : `${openItems.count} offene Rechnungen`;

  const hasCurrentMonthDays = currentMonth.aggregate.days > 0;
  const deltaNum = dailyAverageDeltaPercent !== null ? Number(dailyAverageDeltaPercent) : null;
  const deltaLessOrEqual = deltaNum !== null && deltaNum <= 0;

  let monthHint = "Noch keine Messwerte";
  let monthHintIcon: LucideIcon | undefined;
  let monthHintClass = "text-muted-foreground";
  if (hasCurrentMonthDays && deltaNum !== null) {
    monthHint = `${formatNumber(Math.abs(deltaNum), 1)} % Ø pro Tag zum Vormonat`;
    monthHintIcon = deltaLessOrEqual ? ArrowDownRight : ArrowUpRight;
    monthHintClass = deltaLessOrEqual ? "text-positive" : "text-warning";
  }

  const cards: Card[] = [
    {
      to: "/rechnungen",
      label: "Offene Posten",
      icon: Wallet,
      value: formatEur(openItems.grossAmount),
      hint: openHint,
      valueClass: hasOpen ? "text-warning" : "text-positive",
      hintClass: "text-muted-foreground",
    },
    {
      to: "/rechnungen",
      label: "Nächste Abbuchung",
      icon: CalendarClock,
      value: nextCollection ? formatEur(nextCollection.grossAmount) : "—",
      hint: nextCollection ? formatDate(nextCollection.date) : "Keine Abbuchung angekündigt",
      valueClass: "text-foreground",
      hintClass: "text-muted-foreground",
    },
    {
      to: "/verbrauch",
      label: "Verbrauch diesen Monat",
      icon: Activity,
      value: hasCurrentMonthDays ? formatKwh(currentMonth.aggregate.consumptionKwh, 2) : "—",
      hint: monthHint,
      hintIcon: monthHintIcon,
      valueClass: "text-foreground",
      hintClass: monthHintClass,
    },
    {
      to: "/verbrauch",
      label: "Ersparnis gegenüber Grundversorgung",
      icon: SunMedium,
      value: formatEur(year.savingsGross),
      hint: `${formatKwh(year.pvKwh, 0)} Solarstrom in ${year.year}`,
      valueClass: "text-foreground",
      hintClass: "text-muted-foreground",
    },
  ];

  return (
    <div className="grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-4">
      {cards.map((card) => {
        const Icon = card.icon;
        const HintIcon = card.hintIcon;
        return (
          <Link
            key={card.label}
            to={card.to}
            className="group rounded-3xl bg-card p-4 shadow-card ring-1 ring-border/70 transition-all duration-300 hover:-translate-y-0.5 hover:shadow-lift sm:p-5"
          >
            <div className="flex items-start justify-between gap-2">
              <span className="text-[12px] font-medium leading-snug text-muted-foreground">{card.label}</span>
              <span className="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-secondary text-primary transition-colors group-hover:bg-primary group-hover:text-primary-foreground">
                <Icon className="h-4 w-4" strokeWidth={1.9} />
              </span>
            </div>
            <p className={`mt-3 text-[21px] font-semibold tracking-tight tnum sm:text-[23px] ${card.valueClass}`}>
              {card.value}
            </p>
            <p className={`mt-1 flex items-center gap-1 text-[11px] ${card.hintClass}`}>
              {HintIcon ? <HintIcon className="h-3 w-3 shrink-0" /> : null}
              <span>{card.hint}</span>
            </p>
          </Link>
        );
      })}
    </div>
  );
}
