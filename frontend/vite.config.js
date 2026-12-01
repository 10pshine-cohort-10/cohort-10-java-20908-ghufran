import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // the backend only accepts requests from this address (CORS), so the preview uses it too
  preview: { port: 5173, strictPort: true },
})
