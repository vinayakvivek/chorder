import '@fontsource-variable/atkinson-hyperlegible-next/index.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { HOME } from './firebase';
import './styles.css';

// Firebase serves the same site on two addresses; everyone meets on one, where sign-in works everywhere.
if (location.hostname === HOME.replace('.firebaseapp.com', '.web.app')) {
  location.replace(`https://${HOME}/${location.hash}`);
} else {
  createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>);
  if (import.meta.env.PROD) navigator.serviceWorker?.register('/sw.js').catch(console.error);
}
