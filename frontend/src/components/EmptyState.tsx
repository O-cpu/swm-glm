import { Inbox } from "lucide-react";

interface EmptyStateProps {
  title?: string;
  hint?: string;
}

export default function EmptyState({ title = "Keine Daten vorhanden", hint }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center justify-center rounded-3xl bg-card px-6 py-14 text-center shadow-card ring-1 ring-border/70">
      <span className="grid h-11 w-11 place-items-center rounded-full bg-secondary text-muted-foreground">
        <Inbox className="h-5 w-5" />
      </span>
      <p className="mt-4 text-[14px] font-medium">{title}</p>
      {hint ? <p className="mt-1 text-[12px] text-muted-foreground">{hint}</p> : null}
    </div>
  );
}
