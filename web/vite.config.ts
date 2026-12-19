import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { readFileSync } from "node:fs";

const cambios = (() => { try { return readFileSync(new URL("../CHANGELOG.md", import.meta.url), "utf8"); } catch { return ""; } })();
const version = JSON.parse(readFileSync(new URL("../package.json", import.meta.url), "utf8")).version;

export default defineConfig({
  plugins: [react()],
  define: { __APP_VERSION__: JSON.stringify(version), __CHANGELOG__: JSON.stringify(cambios) },
  server: { proxy: { "/api": "http://localhost:3000" } },
  build: { outDir: "dist", emptyOutDir: true },
});
