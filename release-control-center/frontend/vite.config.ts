import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

// In development the API runs on :8090; in production the bundle is served by the Spring Boot jar.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    proxy: { "/api": "http://localhost:8090", "/actuator": "http://localhost:8090" },
  },
  build: { outDir: "dist", sourcemap: true },
  test: { environment: "node" },
});
