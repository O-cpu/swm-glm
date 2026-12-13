import { createFileRoute } from "@tanstack/react-router";
import { useGetDashboard } from "@/api/generated/endpoints";
import DashboardHeader from "@/components/dashboard/DashboardHeader";
import DashboardSkeleton from "@/components/dashboard/DashboardSkeleton";
import KpiCards from "@/components/dashboard/KpiCards";
import LastInvoiceCard from "@/components/dashboard/LastInvoiceCard";
import MonthlyChartCard from "@/components/dashboard/MonthlyChartCard";
import NotificationsStrip from "@/components/dashboard/NotificationsStrip";
import PriceCard from "@/components/dashboard/PriceCard";
import QuickActions from "@/components/dashboard/QuickActions";
import SolarCard from "@/components/dashboard/SolarCard";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";

export const Route = createFileRoute("/_authed/")({
  component: DashboardPage,
});

function DashboardPage() {
  const dashboardQuery = useGetDashboard();
  useDocumentTitle("Übersicht");

  if (dashboardQuery.isPending) return <DashboardSkeleton />;

  if (dashboardQuery.isError || !dashboardQuery.data) {
    return (
      <section className="rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70">
        <h1 className="font-heading text-xl font-semibold tracking-tight">Übersicht konnte nicht geladen werden</h1>
        <p className="mt-2 text-[13px] text-muted-foreground">
          Die Daten sind aktuell nicht erreichbar. Bitte versuchen Sie es erneut.
        </p>
        <button
          type="button"
          onClick={() => void dashboardQuery.refetch()}
          className="mt-4 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Erneut versuchen
        </button>
      </section>
    );
  }

  const data = dashboardQuery.data;

  return (
    <div className="animate-rise-in space-y-5">
      <DashboardHeader header={data.header} asOf={data.asOf} />
      <NotificationsStrip notifications={data.notifications} />
      <KpiCards dashboard={data} />

      <div className="grid gap-5 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <SolarCard currentMonth={data.currentMonth} recentPv={data.recentPv} />
        </div>
        <LastInvoiceCard invoice={data.lastInvoice} />
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <MonthlyChartCard months={data.chartMonths} />
        </div>
        <div className="space-y-5">
          <PriceCard tariff={data.tariff} />
          <QuickActions />
        </div>
      </div>
    </div>
  );
}
