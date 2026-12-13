import { createFileRoute, Outlet, redirect } from "@tanstack/react-router";
import { ensureSessionBootstrapped, isAuthenticated } from "@/api/session";
import AppShell from "@/components/AppShell";

// Wait for the once-per-load cookie refresh before rendering any private screen so the portal never flashes.
export const Route = createFileRoute("/_authed")({
  beforeLoad: async ({ location }) => {
    await ensureSessionBootstrapped();
    if (!isAuthenticated()) {
      throw redirect({ to: "/login", search: { returnTo: location.href } });
    }
  },
  component: AuthedLayout,
});

function AuthedLayout() {
  return (
    <AppShell>
      <Outlet />
    </AppShell>
  );
}
