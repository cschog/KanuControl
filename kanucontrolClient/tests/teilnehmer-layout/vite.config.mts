import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";
import { realpathSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
const root = realpathSync(fileURLToPath(new URL("../..", import.meta.url)));
export default defineConfig({
  root,
  define: { __APP_VERSION__: JSON.stringify("2.11.1-test") },
  plugins: [react()],
  cacheDir: join(tmpdir(), "kanucontrol-teilnehmer-layout-vite"),
  resolve: { alias: { "@": `${root}/src` } },
  optimizeDeps: { entries: ["tests/teilnehmer-layout/index.html"] },
  server: { host: "127.0.0.1", port: 5186, fs: { allow: [root, realpathSync(`${root}/node_modules`)] } },
});
