import React from "react";
import ReactDOM from "react-dom/client";
import App from "./App";
import { ThemeProvider } from "./contexts/ThemeContext";
import "./styles/globals.css";

const root = ReactDOM.createRoot(document.getElementById("root"));
root.render(
  <React.StrictMode>
    <ThemeProvider>
      <App />
    </ThemeProvider>
  </React.StrictMode>
);

/**
 * Register the service worker that makes the app installable.
 *
 * Service workers only register in a secure context (HTTPS, or localhost).
 * Served over plain HTTP from a LAN address this silently does nothing and the
 * app still works as an ordinary site — Chrome then offers "Add to Home
 * screen" rather than a full standalone install.
 */
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    const swUrl = `${process.env.PUBLIC_URL || ""}/sw.js`;
    navigator.serviceWorker.register(swUrl).catch((err) => {
      console.info("Service worker not registered:", err.message);
    });
  });
}
