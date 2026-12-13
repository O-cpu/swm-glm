import { useState, type FormEvent } from "react";
import { createFileRoute, redirect, useRouter } from "@tanstack/react-router";
import { Lock, LogIn, Sun, User } from "lucide-react";
import { mapLoginError } from "@/api/errors";
import { useLogin } from "@/api/generated/endpoints";
import { ensureSessionBootstrapped, isAuthenticated, safeReturnTo, setAccessToken } from "@/api/session";
import DemoFooter from "@/components/DemoFooter";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";
import { queryClient } from "@/queryClient";

interface LoginSearch {
  returnTo?: string;
}

export const Route = createFileRoute("/login")({
  validateSearch: (search: Record<string, unknown>): LoginSearch => ({
    returnTo: typeof search.returnTo === "string" ? search.returnTo : undefined,
  }),
  beforeLoad: async () => {
    await ensureSessionBootstrapped();
    if (isAuthenticated()) throw redirect({ to: "/" });
  },
  component: LoginPage,
});

function LoginPage() {
  const router = useRouter();
  const { returnTo } = Route.useSearch();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const loginMutation = useLogin();
  useDocumentTitle("Anmeldung");

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError("");
    try {
      const response = await loginMutation.mutateAsync({
        data: { username: username.trim(), password },
      });
      setAccessToken(response.accessToken);
      queryClient.clear();
      void router.history.push(safeReturnTo(returnTo));
    } catch (err) {
      setError(mapLoginError(err));
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-background">
      <div className="flex flex-1 items-center justify-center px-4 py-10">
        <div className="w-full max-w-md">
          <div className="mb-8 text-center">
            <div className="mb-4 inline-flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-br from-solar to-primary text-white shadow-sm">
              <Sun className="h-7 w-7" strokeWidth={2.2} />
            </div>
            <div>
              <span className="inline-block rounded-full bg-secondary px-2.5 py-0.5 text-[10.5px] font-semibold uppercase tracking-[0.14em] text-primary">
                Demo · MUSTER company GmbH
              </span>
            </div>
            <h1 className="mt-3 font-heading text-3xl font-semibold tracking-tight">Mieterstrom Portal</h1>
            <p className="mt-2 text-muted-foreground">Melden Sie sich mit Ihren Zugangsdaten an.</p>
          </div>

          <form
            onSubmit={(event) => void submit(event)}
            className="space-y-5 rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70 sm:p-8"
          >
            {error ? (
              <p
                role="alert"
                className="rounded-2xl bg-destructive/10 px-4 py-3 text-[13px] font-medium text-destructive"
              >
                {error}
              </p>
            ) : null}

            <div className="space-y-2">
              <label htmlFor="login-username" className="text-[13px] font-medium">
                Benutzername
              </label>
              <div className="relative">
                <User
                  className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
                  aria-hidden="true"
                />
                <input
                  id="login-username"
                  autoComplete="username"
                  autoFocus
                  required
                  value={username}
                  onChange={(event) => setUsername(event.target.value)}
                  placeholder="demo-user"
                  className="h-12 w-full rounded-2xl border border-input bg-background pl-10 pr-4 text-[14px] transition-colors placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                />
              </div>
            </div>

            <div className="space-y-2">
              <label htmlFor="login-password" className="text-[13px] font-medium">
                Passwort
              </label>
              <div className="relative">
                <Lock
                  className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
                  aria-hidden="true"
                />
                <input
                  id="login-password"
                  type="password"
                  autoComplete="current-password"
                  required
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  placeholder="••••••••••••"
                  className="h-12 w-full rounded-2xl border border-input bg-background pl-10 pr-4 text-[14px] transition-colors placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={loginMutation.isPending}
              className="flex h-12 w-full items-center justify-center gap-2 rounded-2xl bg-primary text-[14px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90 disabled:opacity-50"
            >
              <LogIn className="h-4 w-4" />
              {loginMutation.isPending ? "Wird angemeldet …" : "Anmelden"}
            </button>
          </form>

          <p className="mt-6 text-center text-[12px] text-muted-foreground">
            Demo-Zugang: Benutzername <span className="font-medium text-foreground">demo-user</span>, Passwort{" "}
            <span className="font-medium text-foreground">demo-user123</span>
          </p>
        </div>
      </div>
      <DemoFooter className="text-center" />
    </div>
  );
}
