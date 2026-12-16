import { defineConfig } from "vitest/config";
export default defineConfig({
  test: {
    include: ["tests/**/*.test.{ts,tsx}"],
    environment: "jsdom",
    coverage: { include: ["lib/**/*.ts"], reporter: ["text", "lcov", "html"] },
  },
});
