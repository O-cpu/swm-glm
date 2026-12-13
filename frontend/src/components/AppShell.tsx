import type { ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Link, useLocation, useNavigate } from "@tanstack/react-router";
import {
  Activity,
  LayoutDashboard,
  LifeBuoy,
  LogOut,
  ReceiptText,
  Sun,
  UserRound,
  type LucideIcon,
} from "lucide-react";
import { getGetDashboardQueryKey, useLogout } from "@/api/generated/endpoints";
import type { DashboardResponse } from "@/api/generated/model";
import { clearSession } from "@/api/session";
import DemoFooter from "@/components/DemoFooter";

interface NavItem {
  to: "/" | "/verbrauch" | "/rechnungen" | "/profil" | "/support";
  label: string;
  icon: LucideIcon;
}

const NAV: NavItem[] = [
  { to: "/", label: "Übersicht", icon: LayoutDashboard },
  { to: "/verbrauch", label: "Verbrauch", icon: Activity },
  { to: "/rechnungen", label: "Rechnungen", icon: ReceiptText },
  { to: "/profil", label: "Profil", icon: UserRound },
  { to: "/support", label: "Support", icon: LifeBuoy },
];

function initialsOf(fullName: string | undefined): string {
  if (!fullName) return "AM";
  return fullName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? "")
    .join("");
}

export default function AppShell({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const logoutMutation = useLogout();

  const cachedDashboard = queryClient.getQueryData<DashboardResponse>(getGetDashboardQueryKey());
  const displayName = cachedDashboard?.header.fullName ?? "Demo-Konto";
  const initials = initialsOf(cachedDashboard?.header.fullName);

  const isActive = (to: string) => (to === "/" ? pathname === "/" : pathname.startsWith(to));

  const handleLogout = async () => {
    try {
      await logoutMutation.mutateAsync({ data: {} });
    } catch {
      // Clear local session even if the server already expired the token.
    } finally {
      clearSession();
      queryClient.clear();
      await navigate({ to: "/login" });
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-background">
      <header className="sticky top-0 z-30 border-b border-border/60 bg-background/85 backdrop-blur-md">
        <div className="mx-auto flex h-16 w-full max-w-[1280px] items-center gap-8 px-4 sm:px-6 lg:px-8">
          <Link to="/" className="flex items-center gap-2.5">
            <span className="grid h-9 w-9 place-items-center rounded-2xl bg-gradient-to-br from-solar to-primary text-white shadow-sm">
              <Sun className="h-[18px] w-[18px]" strokeWidth={2.2} />
            </span>
            <span className="leading-tight">
              <span className="block font-heading text-[15px] font-semibold tracking-tight">Mieterstrom</span>
              <span className="block text-[10px] font-medium uppercase tracking-[0.18em] text-muted-foreground">
                Demo-Portal
              </span>
            </span>
          </Link>

          <nav aria-label="Hauptnavigation" className="hidden items-center gap-1 md:flex">
            {NAV.map((item) => {
              const active = isActive(item.to);
              return (
                <Link
                  key={item.to}
                  to={item.to}
                  className={
                    "rounded-full px-3.5 py-2 text-[13px] font-medium transition-colors " +
                    (active
                      ? "bg-secondary text-primary"
                      : "text-muted-foreground hover:bg-secondary/60 hover:text-foreground")
                  }
                >
                  {item.label}
                </Link>
              );
            })}
          </nav>

          <div className="ml-auto flex items-center gap-2.5">
            <span
              className="hidden h-9 w-9 place-items-center rounded-full bg-secondary text-[12px] font-semibold text-primary sm:grid"
              aria-label={displayName}
            >
              {initials}
            </span>
            <button
              type="button"
              aria-label="Abmelden"
              onClick={() => void handleLogout()}
              disabled={logoutMutation.isPending}
              className="flex items-center gap-1.5 rounded-full px-3 py-2 text-[13px] font-medium text-muted-foreground transition-colors hover:bg-secondary/60 hover:text-foreground disabled:opacity-50"
            >
              <LogOut className="h-4 w-4" />
              <span className="hidden sm:inline">Abmelden</span>
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-[1280px] flex-1 px-4 pb-28 pt-6 sm:px-6 lg:px-8 lg:pb-14">{children}</main>

      <DemoFooter className="mb-16 md:mb-0" />

      <nav
        aria-label="Mobile Navigation"
        className="fixed inset-x-0 bottom-0 z-40 border-t border-border/70 bg-card/95 pb-[env(safe-area-inset-bottom)] backdrop-blur-md md:hidden"
      >
        <div className="grid grid-cols-5">
          {NAV.map((item) => {
            const active = isActive(item.to);
            const Icon = item.icon;
            return (
              <Link
                key={item.to}
                to={item.to}
                className={
                  "flex flex-col items-center gap-1 py-2.5 text-[10px] font-medium transition-colors " +
                  (active ? "text-primary" : "text-muted-foreground")
                }
              >
                <Icon className="h-[18px] w-[18px]" strokeWidth={active ? 2.4 : 1.9} />
                {item.label}
              </Link>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
