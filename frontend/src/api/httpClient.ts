import { getAccessToken, notifyUnauthorized, refreshAccessToken } from "@/api/session";

export interface ProblemFieldError {
  field: string;
  message: string;
}

export interface ProblemDetailPayload {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  instance?: string;
  errors?: ProblemFieldError[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string | undefined;
  readonly detail: string | undefined;
  readonly errors: ProblemFieldError[];
  readonly retryAfterSeconds: number | undefined;

  constructor(status: number, problem: ProblemDetailPayload, retryAfterSeconds?: number) {
    super(problem.detail ?? problem.title ?? `HTTP ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.code = problem.code;
    this.detail = problem.detail;
    this.errors = problem.errors ?? [];
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

const NO_BEARER_URLS = ["/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/public/build"];
const NO_AUTO_REFRESH_URLS = ["/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/password"];

function stripQuery(url: string): string {
  const idx = url.indexOf("?");
  return idx >= 0 ? url.slice(0, idx) : url;
}

function shouldAttachBearer(url: string): boolean {
  const path = stripQuery(url);
  return !NO_BEARER_URLS.includes(path);
}

function shouldRetryOnUnauthorized(url: string): boolean {
  const path = stripQuery(url);
  return !NO_AUTO_REFRESH_URLS.includes(path);
}

async function parseApiError(response: Response): Promise<ApiError> {
  const retryHeader = response.headers.get("Retry-After");
  const retryAfterSeconds = retryHeader ? Number.parseInt(retryHeader, 10) : undefined;

  let problem: ProblemDetailPayload = {};
  const contentType = response.headers.get("Content-Type") ?? "";
  if (contentType.includes("json")) {
    try {
      problem = (await response.json()) as ProblemDetailPayload;
    } catch {
      problem = {};
    }
  }
  return new ApiError(response.status, problem, Number.isFinite(retryAfterSeconds) ? retryAfterSeconds : undefined);
}

async function executeFetch(url: string, options: RequestInit): Promise<Response> {
  const headers = new Headers(options.headers);
  const token = getAccessToken();
  if (token && shouldAttachBearer(url)) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  return fetch(url, {
    ...options,
    headers,
    credentials: "include",
  });
}

async function fetchWithRefresh(url: string, options: RequestInit): Promise<Response> {
  let response = await executeFetch(url, options);

  if (response.status === 401 && shouldRetryOnUnauthorized(url)) {
    const newToken = await refreshAccessToken();
    if (newToken) {
      response = await executeFetch(url, options);
    }
    if (response.status === 401) {
      notifyUnauthorized();
      throw await parseApiError(response);
    }
  }

  return response;
}

/**
 * Custom fetch mutator used by the Orval-generated API client.
 */
export async function customFetch<T>(url: string, options: RequestInit = {}): Promise<T> {
  const response = await fetchWithRefresh(url, options);

  if (!response.ok) {
    throw await parseApiError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get("Content-Type") ?? "";
  if (contentType.includes("application/pdf")) {
    return (await response.blob()) as T;
  }
  if (contentType.includes("json")) {
    return (await response.json()) as T;
  }
  return (await response.text()) as T;
}

/**
 * Downloads an invoice PDF via authenticated fetch (Bearer header) and saves the blob in the browser.
 */
export async function downloadInvoicePdf(invoiceNumber: string): Promise<void> {
  const url = `/api/v1/invoices/${encodeURIComponent(invoiceNumber)}/pdf`;
  const response = await fetchWithRefresh(url, {
    method: "GET",
    headers: {
      Accept: "application/pdf, application/problem+json",
    },
  });

  if (!response.ok) {
    throw await parseApiError(response);
  }

  const blob = await response.blob();
  const disposition = response.headers.get("Content-Disposition") ?? "";
  const match = /filename="([^"]+)"/.exec(disposition);
  const filename = match?.[1] ?? `Rechnung_${invoiceNumber}.pdf`;

  const objectUrl = URL.createObjectURL(blob);
  try {
    const anchor = document.createElement("a");
    anchor.href = objectUrl;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}
