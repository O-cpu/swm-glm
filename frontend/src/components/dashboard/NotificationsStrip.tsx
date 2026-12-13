import { useState } from "react";
import { CalendarClock, Gauge, ReceiptText, Tag, X, type LucideIcon } from "lucide-react";
import type { NotificationItem, NotificationType } from "@/api/generated/model";
import { formatDate } from "@/lib/format";

const ICONS: Record<NotificationType, LucideIcon> = {
  INVOICE: ReceiptText,
  COLLECTION: CalendarClock,
  METER: Gauge,
  PRICE_CHANGE: Tag,
};

export default function NotificationsStrip({ notifications }: { notifications: NotificationItem[] }) {
  const [dismissed, setDismissed] = useState<string[]>([]);

  const keyOf = (note: NotificationItem) => `${note.type}-${note.date}-${note.invoiceNumber ?? ""}`;
  const visible = notifications.filter((note) => !dismissed.includes(keyOf(note)));

  if (!visible.length) return null;

  return (
    <div className="no-scrollbar -mx-1 flex gap-3 overflow-x-auto px-1 pb-1">
      {visible.map((note) => {
        const Icon = ICONS[note.type];
        const key = keyOf(note);
        return (
          <div
            key={key}
            className="group flex min-w-[268px] flex-1 items-start gap-3 rounded-2xl bg-card px-4 py-3 shadow-card ring-1 ring-border/70 transition-shadow hover:shadow-lift"
          >
            <span className="mt-0.5 grid h-8 w-8 shrink-0 place-items-center rounded-full bg-secondary text-primary">
              <Icon className="h-4 w-4" />
            </span>
            <div className="min-w-0">
              <p className="text-[13px] font-medium leading-snug text-foreground">{note.text}</p>
              <p className="mt-0.5 text-[11px] text-muted-foreground tnum">{formatDate(note.date)}</p>
            </div>
            <button
              type="button"
              aria-label="Hinweis schließen"
              onClick={() => setDismissed((prev) => [...prev, key])}
              className="-mr-1 -mt-1 ml-auto grid h-7 w-7 shrink-0 place-items-center rounded-full text-muted-foreground/70 transition-colors hover:bg-secondary hover:text-foreground"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
