import { defineConfig } from "orval";

export default defineConfig({
  mieterstrom: {
    input: {
      target: "../openapi/openapi.yaml",
    },
    output: {
      mode: "split",
      target: "src/api/generated/endpoints.ts",
      schemas: "src/api/generated/model",
      client: "react-query",
      httpClient: "fetch",
      clean: true,
      override: {
        mutator: {
          path: "src/api/httpClient.ts",
          name: "customFetch",
        },
        fetch: {
          includeHttpResponseReturnType: false,
        },
      },
    },
  },
});
