// In-memory JWT access token session; tokens are never persisted in browser Web Storage.

let accessToken: string | null = null;
let bootstrapDone = false;
let bootstrapPromise: Promise<boolean> | null = null;
let inflightRefresh: Promise<string | null> | null = null;
let unauthorizedHandler: (() => void) | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function isAuthenticated(): boolean {
  return accessToken !== null;
}

export function setAccessToken(token: string | null): void {
  accessToken = token;
  bootstrapDone = true;
}

export function clearSession(): void {
  accessToken = null;
  bootstrapDone = true;
}

export function registerUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

export function notifyUnauthorized(): void {
  accessToken = null;
  bootstrapDone = true;
  unauthorizedHandler?.();
}

/**
 * Single-flight refresh against POST /api/v1/auth/refresh using the HttpOnly cookie.
 * Concurrent callers share the same in-flight request.
 */
export async function refreshAccessToken(): Promise<string | null> {
  if (inflightRefresh) {
    return inflightRefresh;
  }

  inflightRefresh = (async () => {
    try {
      const response = await fetch("/api/v1/auth/refresh", {
        method: "POST",
        credentials: "include",
      });
      if (!response.ok) {
        accessToken = null;
        return null;
      }
      const payload = (await response.json()) as { accessToken?: unknown };
      if (typeof payload.accessToken === "string" && payload.accessToken.length > 0) {
        accessToken = payload.accessToken;
        return accessToken;
      }
      accessToken = null;
      return null;
    } catch {
      accessToken = null;
      return null;
    } finally {
      inflightRefresh = null;
    }
  })();

  return inflightRefresh;
}

/**
 * Runs once per full page load before private routes render so the portal never flashes unauthenticated.
 */
export async function ensureSessionBootstrapped(): Promise<boolean> {
  if (bootstrapDone) {
    return accessToken !== null;
  }
  if (!bootstrapPromise) {
    bootstrapPromise = refreshAccessToken().then((token) => {
      bootstrapDone = true;
      bootstrapPromise = null;
      return token !== null;
    });
  }
  return bootstrapPromise;
}

/**
 * Accepts only same-site paths, rejecting protocol-relative URLs, backslashes, or schemes.
 */
export function safeReturnTo(value: string | undefined): string {
  if (!value) return "/";
  const trimmed = value.trim();
  if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.startsWith("/\\")) {
    return "/";
  }
  if (/^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(trimmed) || trimmed.includes("://")) {
    return "/";
  }
  if (trimmed === "/login" || trimmed.startsWith("/login?") || trimmed.startsWith("/login/")) {
    return "/";
  }
  return trimmed;
}
