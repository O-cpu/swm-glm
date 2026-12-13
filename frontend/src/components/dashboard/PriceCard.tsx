import type { TariffResponse } from "@/api/generated/model";
import { formatCt, formatEur } from "@/lib/format";

export default function PriceCard({ tariff }: { tariff: TariffResponse }) {
  return (
    <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
      <div className="flex items-baseline justify-between gap-2">
        <h2 className="font-heading text-[17px] font-semibold tracking-tight">Ihr Tarif</h2>
        <span className="text-[11px] font-medium text-muted-foreground">{tariff.name}</span>
      </div>

      <div className="mt-4 space-y-2.5">
        <div className="flex items-center justify-between rounded-2xl bg-secondary/60 px-3.5 py-3">
          <div>
            <span className="block text-[12px] font-medium text-foreground">Arbeitspreis</span>
            <span className="block text-[10.5px] text-muted-foreground tnum">
              {tariff.referenceName}: {formatCt(tariff.referenceEnergyPriceGrossCt, 2)}
            </span>
          </div>
          <span className="text-[15px] font-semibold tracking-tight text-primary tnum">
            {formatCt(tariff.energyPriceGrossCt, 2)}
          </span>
        </div>

        <div className="flex items-center justify-between rounded-2xl bg-secondary/60 px-3.5 py-3">
          <div>
            <span className="block text-[12px] font-medium text-foreground">Grundpreis</span>
            <span className="block text-[10.5px] text-muted-foreground tnum">
              {tariff.referenceName}: {formatEur(tariff.referenceBasePriceGross)} / Monat
            </span>
          </div>
          <span className="text-[15px] font-semibold tracking-tight text-foreground tnum">
            {formatEur(tariff.basePriceGross)} / Monat
          </span>
        </div>
      </div>

      <p className="mt-3 text-[11px] leading-relaxed text-muted-foreground">
        Gedeckelt auf 90 % des genannten Grundversorgungstarifs. Ein Arbeitspreis für den gesamten Verbrauch.
      </p>
    </section>
  );
}
