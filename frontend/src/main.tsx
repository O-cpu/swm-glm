import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { QueryClientProvider } from "@tanstack/react-query";
import { RouterProvider } from "@tanstack/react-router";
import "@fontsource/inter/400.css";
import "@fontsource/inter/500.css";
import "@fontsource/inter/600.css";
import "@fontsource/inter/700.css";
import { registerUnauthorizedHandler } from "@/api/session";
import { queryClient } from "./queryClient";
import { router } from "./router";
import "./index.css";

registerUnauthorizedHandler(() => {
  queryClient.clear();
  const currentPath = window.location.pathname + window.location.search;
  if (!window.location.pathname.startsWith("/login")) {
    void router.navigate({
      to: "/login",
      search: { returnTo: currentPath },
    });
  }
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
);
