import type { DashboardHeaderSummary } from "@/api/generated/model";
import { formatDate } from "@/lib/format";

interface DashboardHeaderProps {
  header: DashboardHeaderSummary;
  asOf: string;
}

export default function DashboardHeader({ header, asOf }: DashboardHeaderProps) {
  const firstName = header.fullName.split(/\s+/)[0] ?? header.fullName;

  return (
    <header className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <p className="text-[11px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">Übersicht</p>
        <h1 className="mt-2 font-heading text-[26px] font-semibold leading-tight tracking-tight sm:text-3xl">
          Guten Tag, {firstName}.
        </h1>
        <p className="mt-2 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-[12px] text-muted-foreground">
          <span className="tnum">Kundennummer {header.customerNumber}</span>
          <span aria-hidden="true">·</span>
          <span className="tnum">Vertragsnummer {header.contractNumber}</span>
          <span aria-hidden="true">·</span>
          <span>{header.serviceAddress}</span>
        </p>
      </div>
      <p className="text-[11px] text-muted-foreground tnum">
        Simulierte Messwerte bis {formatDate(asOf)} · automatisch übermittelt
      </p>
    </header>
  );
}
