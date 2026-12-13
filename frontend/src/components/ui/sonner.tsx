import { Toaster as Sonner } from "sonner";

export function Toaster() {
  return (
    <Sonner
      position="bottom-right"
      toastOptions={{
        classNames: {
          toast: "rounded-2xl border-border bg-card text-foreground shadow-lift",
          description: "text-muted-foreground",
        },
      }}
    />
  );
}
