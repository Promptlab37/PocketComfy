import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

const jadro = process.env.POCKETCOMFY_CORE ?? "http://127.0.0.1:8195";
const comfy = process.env.POCKETCOMFY_COMFY ?? "http://127.0.0.1:8188";
const spoustec = process.env.POCKETCOMFY_SERVER ?? "http://127.0.0.1:8199";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5190,
    strictPort: true,
    proxy: {
      "/core": {
        target: jadro,
        changeOrigin: true,
        rewrite: (cesta) => cesta.replace(/^\/core/, ""),
      },
      "/comfy": {
        target: comfy,
        changeOrigin: true,
        ws: true,
        rewrite: (cesta) => cesta.replace(/^\/comfy/, ""),
        configure: (proxy) => {
          proxy.on("proxyReq", (req) => req.setHeader("origin", comfy));
          proxy.on("proxyReqWs", (req) => req.setHeader("origin", comfy));
        },
      },
      "/modely": {
        target: spoustec,
        changeOrigin: true,
      },
      "^/(status$|api/)": {
        target: spoustec,
        changeOrigin: true,
      },
      "^/galerie/": {
        target: spoustec,
        changeOrigin: true,
      },
      "^/sluzby/": {
        target: spoustec,
        changeOrigin: true,
      },
      "^/higgs/": {
        target: spoustec,
        changeOrigin: true,
      },
    },
  },
  preview: {
    port: 5190,
    strictPort: true,
  },
  build: {
    outDir: "dist",
    sourcemap: false,
  },
});
