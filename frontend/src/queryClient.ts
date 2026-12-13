import { QueryClient } from "@tanstack/react-query";
import { ApiError } from "@/api/httpClient";

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (failureCount, error) => {
        if (error instanceof ApiError && [400, 401, 403, 404, 422, 429].includes(error.status)) {
          return false;
        }
        return failureCount < 1;
      },
    },
  },
});
