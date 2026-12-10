import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const proxy = {
  '/api': process.env.BUSROUTE_API_TARGET || 'http://127.0.0.1:8084',
};

export default defineConfig({
  plugins: [react()],
  server: { port: 3000, strictPort: true, proxy },
  preview: { proxy },
});
