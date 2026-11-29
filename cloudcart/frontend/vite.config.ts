import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

// Dev server proxies the API to the Spring Boot backend on :8081; production serves the bundle from the jar.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { "/api": "http://localhost:8081", "/actuator": "http://localhost:8081" },
  },
  build: { outDir: "dist", sourcemap: true },
  test: { environment: "node" },
});
