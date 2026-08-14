import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig(({ mode }) => {
  const environment = loadEnv(mode, ".", "");
  return {
    plugins: [react()],
    server: {
      host: "127.0.0.1",
      // LOCAL DEMO ONLY — accept the Tailscale Funnel hostname; never commit.
      allowedHosts: ["isaacs-macbook-pro.tail8f55c4.ts.net"],
      proxy: {
        "/api": environment.ENROLA_API_URL ?? "http://127.0.0.1:4186"
      }
    }
  };
});
