import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, ".", "ENROLA_");
  return {
    plugins: [react()],
    server: {
      host: "127.0.0.1",
      proxy: {
        "/api": env.ENROLA_BACKEND_URL ?? "http://127.0.0.1:4186"
      }
    }
  };
});
