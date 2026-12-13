import { Link } from "@tanstack/react-router";
import { CreditCard, Gauge, LifeBuoy, ReceiptText, type LucideIcon } from "lucide-react";

interface Action {
  to: "/verbrauch" | "/profil" | "/rechnungen" | "/support";
  label: string;
  icon: LucideIcon;
}

const ACTIONS: Action[] = [
  { to: "/verbrauch", label: "Zählerstand ansehen", icon: Gauge },
  { to: "/profil", label: "Zahlungsdaten", icon: CreditCard },
  { to: "/rechnungen", label: "Rechnungen", icon: ReceiptText },
  { to: "/support", label: "Support", icon: LifeBuoy },
];

export default function QuickActions() {
  return (
    <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
      <h2 className="font-heading text-[17px] font-semibold tracking-tight">Schnellzugriff</h2>
      <div className="mt-4 grid grid-cols-2 gap-2.5">
        {ACTIONS.map((action) => {
          const Icon = action.icon;
          return (
            <Link
              key={action.label}
              to={action.to}
              className="group flex flex-col gap-2 rounded-2xl bg-secondary/60 p-3.5 transition-colors hover:bg-secondary"
            >
              <Icon className="h-4 w-4 text-primary" strokeWidth={1.9} />
              <span className="text-[11.5px] font-medium leading-tight text-foreground">{action.label}</span>
            </Link>
          );
        })}
      </div>
    </section>
  );
}
