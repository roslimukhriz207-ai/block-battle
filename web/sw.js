// Keeps a copy of the game on the device so it opens without internet.
// Bump VERSION whenever the game files change, so phones pick up the update.
const VERSION = 'perang-robot-kotak-v10';
const FILES = ['./', 'index.html', 'sorok.html', 'three.min.js', 'peerjs.min.js', 'fonts/press-start-2p.woff2', 'manifest.webmanifest', 'icons/icon-192.png', 'icons/icon-512.png'];
self.addEventListener('install', e => { e.waitUntil(caches.open(VERSION).then(c => c.addAll(FILES))); self.skipWaiting(); });
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k !== VERSION).map(k => caches.delete(k)))));
  self.clients.claim();
});
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  // network first, so updates arrive when online; fall back to the saved copy offline
  e.respondWith(fetch(e.request).then(r => {
    const copy = r.clone(); caches.open(VERSION).then(c => c.put(e.request, copy)); return r;
  }).catch(() => caches.match(e.request, { ignoreSearch: true })));
});
