/* eslint-disable no-restricted-globals */
/**
 * Minimal app-shell service worker.
 *
 * Deliberately conservative: it caches only the static shell so the app opens
 * instantly and shows a useful screen when the phone is off the network.
 *
 * It must NEVER cache backend traffic. /latest_answer is polled every 3s to
 * stream agent progress and /health drives the online indicator — serving
 * either from cache would freeze the UI on a stale response. Those requests
 * are therefore passed straight through to the network.
 */

const CACHE_NAME = "agenticseek-shell-v1";

const SHELL_ASSETS = [
  ".",
  "index.html",
  "manifest.json",
  "favicon.ico",
  "logo192.png",
  "logo512.png",
  "logo-maskable-512.png",
];

// Any request whose path starts with one of these is backend traffic.
const NEVER_CACHE_PATHS = [
  "/query",
  "/latest_answer",
  "/health",
  "/stop",
  "/is_active",
  "/screenshot",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(CACHE_NAME)
      // addAll rejects wholesale if any single asset 404s, which would leave
      // the worker uninstalled; add individually and tolerate misses.
      .then((cache) =>
        Promise.all(
          SHELL_ASSETS.map((asset) =>
            cache.add(asset).catch(() => undefined)
          )
        )
      )
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== CACHE_NAME)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

function isBackendRequest(url) {
  return NEVER_CACHE_PATHS.some((path) => url.pathname.startsWith(path));
}

self.addEventListener("fetch", (event) => {
  const { request } = event;

  if (request.method !== "GET") return;

  let url;
  try {
    url = new URL(request.url);
  } catch {
    return;
  }

  // Backend traffic and cross-origin calls bypass the cache entirely.
  if (isBackendRequest(url) || url.origin !== self.location.origin) {
    return;
  }

  // Navigations: network first so a redeployed build is picked up, falling
  // back to the cached shell when offline.
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request).catch(
        () =>
          caches
            .match("index.html")
            .then((cached) => cached || caches.match("."))
      )
    );
    return;
  }

  // Static assets: cache first, refreshing in the background.
  event.respondWith(
    caches.match(request).then((cached) => {
      const network = fetch(request)
        .then((response) => {
          if (response && response.ok) {
            const copy = response.clone();
            caches
              .open(CACHE_NAME)
              .then((cache) => cache.put(request, copy))
              .catch(() => undefined);
          }
          return response;
        })
        .catch(() => cached);
      return cached || network;
    })
  );
});
