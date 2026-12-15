import { createHash } from 'node:crypto';
import { readdirSync, readFileSync } from 'node:fs';
import react from '@vitejs/plugin-react';
import { defineConfig, type Plugin } from 'vite';

/** Writes sw.js with the list of files this build needs to open offline. */
const offline = (): Plugin => ({
  name: 'offline',
  apply: 'build',
  generateBundle(_, bundle) {
    const built = Object.keys(bundle).filter((file) => file.startsWith('assets/'));
    const files = ['/', ...[...built, ...readdirSync('public')].map((file) => `/${file}`)];
    const version = createHash('sha256').update(files.join() + readFileSync('index.html') + readdirSync('public').map((file) => readFileSync(`public/${file}`).toString('base64'))).digest('hex').slice(0, 12);
    const source = readFileSync('src/sw.js', 'utf8').replace('__FILES__', JSON.stringify(files)).replace('__VERSION__', version);
    this.emitFile({ type: 'asset', fileName: 'sw.js', source });
  },
});

export default defineConfig({
  plugins: [react(), offline()],
  build: { outDir: 'build', chunkSizeWarningLimit: 1000 },
});
