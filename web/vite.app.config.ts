// Empaqueta la pantalla Mementos en un solo HTML para la app de Android (con la letra Caveat dentro, sin pedir nada fuera).
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { writeFileSync, mkdirSync } from "node:fs";

export default defineConfig({
  plugins: [react(), {
    name: "un-solo-html",
    enforce: "post",
    generateBundle(_o, bundle) {
      let js = "", css = "";
      for (const f of Object.values(bundle)) {
        if (f.type === "chunk") js += f.code;
        else if (f.fileName.endsWith(".css")) css += String(f.source);
      }
      for (const k of Object.keys(bundle)) delete bundle[k];
      css = css.replace(/,\s*url\(["']?data:font\/woff;base64,[^)]*\)\s*format\(["']woff["']\)/g, ""); // con woff2 basta
      const base = "html{color-scheme:light}html.dark{color-scheme:dark}body{margin:0;padding:12px 12px 32px;background:#F4F6FB;color:#0F172A}html.dark body{background:#0B1020;color:#F1F5F9}body .md-pestanas{margin:0 -6px 12px}";
      const html = `<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>${base}${css}</style></head><body><div id="root"></div><script>${js.replace(/<\/script/gi, "<\\/script")}</script></body></html>`;
      mkdirSync(new URL("../app/src/main/assets/", import.meta.url), { recursive: true });
      writeFileSync(new URL("../app/src/main/assets/mementos.html", import.meta.url), html);
    },
  }],
  define: { "process.env.NODE_ENV": JSON.stringify("production") },
  publicDir: false,
  build: {
    outDir: "dist-app", emptyOutDir: true, assetsInlineLimit: 1_000_000, cssCodeSplit: false,
    lib: { entry: "src/mementos/app.tsx", formats: ["iife"], name: "mementosApp", fileName: () => "app.js" },
  },
});
