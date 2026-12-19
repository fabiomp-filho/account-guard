import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const BFF_URL = process.env.BFF_URL ?? 'http://localhost:8090';

// In development the BFF is reached through Vite's proxy, so the app and the
// session cookie share one origin exactly as in production.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/bff': BFF_URL,
    },
  },
  build: {
    outDir: 'dist',
    // Ant Design is most of the bundle; one chunk keeps the setup simple for an app this size
    chunkSizeWarningLimit: 1200,
  },
});
