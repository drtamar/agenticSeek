import axios from "axios";

/**
 * Backend URL resolution.
 *
 * On desktop the backend is usually same-origin or baked in at build time via
 * REACT_APP_BACKEND_URL. On a phone neither is true: the device has to reach a
 * LAN address such as http://192.168.1.50:7777, which is only known at runtime.
 * So the saved value always wins, and we fall back to the build-time value and
 * finally to the current origin.
 */
const STORAGE_KEY = "agenticseek.backendUrl";

const BUILD_TIME_BACKEND_URL = process.env.REACT_APP_BACKEND_URL || "";

/**
 * Strip trailing slashes so callers can safely concatenate `/health` etc.
 */
export function normalizeBackendUrl(url) {
  if (!url) return "";
  return url.trim().replace(/\/+$/, "");
}

export function getBackendUrl() {
  let saved = "";
  try {
    saved = window.localStorage.getItem(STORAGE_KEY) || "";
  } catch {
    // localStorage can throw in private mode / blocked-cookie contexts.
    saved = "";
  }
  const resolved =
    normalizeBackendUrl(saved) ||
    normalizeBackendUrl(BUILD_TIME_BACKEND_URL) ||
    normalizeBackendUrl(window.location.origin);
  return resolved;
}

export function setBackendUrl(url) {
  const normalized = normalizeBackendUrl(url);
  try {
    if (normalized) {
      window.localStorage.setItem(STORAGE_KEY, normalized);
    } else {
      window.localStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // Non-fatal: the app still works for this session.
  }
  return normalized;
}

/**
 * True once the user has explicitly chosen a backend, used to show a
 * first-run prompt instead of a stream of failed requests.
 */
export function hasSavedBackendUrl() {
  try {
    return Boolean(normalizeBackendUrl(window.localStorage.getItem(STORAGE_KEY)));
  } catch {
    return false;
  }
}

export function getDefaultBackendUrl() {
  return (
    normalizeBackendUrl(BUILD_TIME_BACKEND_URL) ||
    normalizeBackendUrl(window.location.origin)
  );
}

function url(path) {
  return `${getBackendUrl()}${path}`;
}

export async function checkHealth() {
  await axios.get(url("/health"), { timeout: 5000 });
  return true;
}

export async function fetchLatestAnswer() {
  const res = await axios.get(url("/latest_answer"), { timeout: 10000 });
  return res.data;
}

/**
 * Note: this request intentionally has no timeout. The backend blocks for the
 * entire agent run, which can take many minutes; progress is surfaced by
 * polling /latest_answer in parallel.
 */
export async function postQuery(query, { ttsEnabled = false } = {}) {
  const res = await axios.post(
    url("/query"),
    { query, tts_enabled: ttsEnabled },
    { timeout: 0 }
  );
  return res.data;
}

export async function stopAgent() {
  await axios.get(url("/stop"), { timeout: 5000 });
}

export async function fetchScreenshot() {
  const timestamp = new Date().getTime();
  const res = await axios.get(
    url(`/screenshots/updated_screen.png?timestamp=${timestamp}`),
    { responseType: "blob", timeout: 10000 }
  );
  return res.data;
}
