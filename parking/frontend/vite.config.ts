import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import fs from "node:fs";
import path from "node:path";

const secrets = path.resolve(__dirname, "../../infra/secrets/parking-frontend");
const backendCa = path.resolve(__dirname, "../../infra/secrets/parking-backend/ca_cert");

export default defineConfig(({ command }) => ({
  plugins: [react(), tailwindcss()],
  resolve: { alias: { "@": path.resolve(__dirname, "src") } },
  server: command !== "serve" ? undefined : {
    port: 5173,
    strictPort: true,
    host: "localhost",
    https: {
      cert: fs.readFileSync(path.join(secrets, "tls_cert")),
      key: fs.readFileSync(path.join(secrets, "tls_key")),
    },
    proxy: {
      "/api": {
        target: process.env.PARKING_BACKEND_URL ?? "https://localhost:8441",
        changeOrigin: true,
        secure: true,
        ca: fs.readFileSync(backendCa),
      } as any,
    },
    fs: { allow: [path.resolve(__dirname, "../..")] },
  },
}));
