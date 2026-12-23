import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { VitePWA } from "vite-plugin-pwa";

export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: "autoUpdate",
      includeAssets: ["icon.svg"],
      manifest: {
        name: "Kotlin RAG Assistant",
        short_name: "RagPWA",
        description: "Streaming RAG Documentation Assistant powered by Kotlin Ktor",
        theme_color: "#7f52ff",
        background_color: "#020617",
        display: "standalone",
        start_url: "/",
        icons: [
          { src: "icon.svg", sizes: "any", type: "image/svg+xml", purpose: "any maskable" },
        ],
      },
    }),
  ],
  server: {
    port: 5175,
    proxy: { "/api": "http://localhost:8083" },
  },
});
