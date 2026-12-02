import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";
import { realpathSync } from "node:fs";
const root = fileURLToPath(new URL("../..", import.meta.url));
export default defineConfig({ root, plugins: [react()], cacheDir: "/private/tmp/kc-airbnb-vite-cache",
  resolve: { alias: { "@": `${root}/src` }, dedupe: ["react", "react-dom"] },
  server: { host: "127.0.0.1", port: 5186, strictPort: true, fs: { allow: [root, realpathSync(`${root}/node_modules`)] } },
});
