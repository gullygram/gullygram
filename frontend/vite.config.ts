import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'path'

// Where the dev server forwards /api, /uploads and /ws.
// Bare `npm run dev` keeps hitting localhost:8080. Under Docker Compose,
// `localhost` inside the frontend container is the container itself, so compose
// sets VITE_PROXY_TARGET=http://backend:8080 to reach the backend service.
const proxyTarget = process.env.VITE_PROXY_TARGET || 'http://localhost:8080'

// https://vitejs.dev/config/
export default defineConfig({
    define: {
        global: 'globalThis',
    },
    resolve: {
        alias: {
            '@': path.resolve(__dirname, './src'),
        },
    },
    server: {
        port: 3000,
        // Bind-mounted source on macOS/Windows doesn't emit native fs events into
        // the container, so HMR needs polling. Opt-in via env to avoid the extra
        // CPU cost for people running the dev server directly on the host.
        watch: process.env.VITE_USE_POLLING
            ? { usePolling: true, interval: 300 }
            : undefined,
        proxy: {
            '/api': {
                target: proxyTarget,
                changeOrigin: true,
            },
            '/uploads': {
                target: proxyTarget,
                changeOrigin: true,
            },
            '/ws': {
                target: proxyTarget,
                ws: true,
                changeOrigin: true,
            },
        },
    },
})
