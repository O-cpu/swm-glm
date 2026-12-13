import { createRootRoute, Outlet } from "@tanstack/react-router";
import { NotFound } from "@/components/NotFound";
import { Toaster } from "@/components/ui/sonner";

export const Route = createRootRoute({
  component: RootLayout,
  notFoundComponent: NotFound,
});

function RootLayout() {
  return (
    <>
      <Outlet />
      <Toaster />
    </>
  );
}
