import { fileURLToPath, URL } from "node:url";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { tanstackRouter } from "@tanstack/router-plugin/vite";

// The TanStack Router plugin must run before the React plugin: it generates src/routeTree.gen.ts from src/routes.
export default defineConfig({
  plugins: [tanstackRouter({ target: "react", autoCodeSplitting: true }), react()],
  resolve: {
    alias: {
      "@": fileURLToPath(new URL("./src", import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      "/api": { target: "http://localhost:8080", changeOrigin: false },
      "/swagger-ui": { target: "http://localhost:8080", changeOrigin: false },
      "/v3": { target: "http://localhost:8080", changeOrigin: false },
    },
  },
});
