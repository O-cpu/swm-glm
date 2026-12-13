function Block({ className = "" }: { className?: string }) {
  return <div className={`animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60 ${className}`} />;
}

export default function DashboardSkeleton() {
  return (
    <div className="space-y-5">
      <div className="space-y-3">
        <div className="h-3 w-24 animate-pulse rounded-full bg-border/70" />
        <div className="h-8 w-72 animate-pulse rounded-full bg-border/70" />
        <div className="h-3 w-96 max-w-full animate-pulse rounded-full bg-border/50" />
      </div>

      <div className="flex gap-3">
        <Block className="h-[74px] flex-1" />
        <Block className="hidden h-[74px] flex-1 sm:block" />
        <Block className="hidden h-[74px] flex-1 lg:block" />
      </div>

      <div className="grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-4">
        {[0, 1, 2, 3].map((i) => (
          <Block key={i} className="h-[118px]" />
        ))}
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        <Block className="h-[420px] lg:col-span-2" />
        <Block className="h-[420px]" />
      </div>
    </div>
  );
}
