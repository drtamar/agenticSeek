import React, { useEffect, useState } from "react";
import {
  getBackendUrl,
  setBackendUrl,
  getDefaultBackendUrl,
  normalizeBackendUrl,
} from "../services/api";
import "./SettingsSheet.css";

/**
 * Bottom sheet for pointing the app at a backend.
 *
 * This exists for mobile: the phone cannot reach the host's localhost, so the
 * user has to supply a LAN address such as http://192.168.1.50:7777 at runtime.
 */
export function SettingsSheet({ isOpen, onClose, onSaved }) {
  const [value, setValue] = useState("");
  const [testState, setTestState] = useState({ status: "idle", message: "" });

  useEffect(() => {
    if (isOpen) {
      setValue(getBackendUrl());
      setTestState({ status: "idle", message: "" });
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const handleTest = async () => {
    const candidate = normalizeBackendUrl(value);
    if (!candidate) {
      setTestState({ status: "error", message: "Enter a URL first." });
      return;
    }
    setTestState({ status: "testing", message: "Connecting..." });
    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 5000);
      const res = await fetch(`${candidate}/health`, {
        signal: controller.signal,
      });
      clearTimeout(timer);
      if (res.ok) {
        setTestState({ status: "ok", message: "Backend reachable." });
      } else {
        setTestState({
          status: "error",
          message: `Backend responded with ${res.status}.`,
        });
      }
    } catch {
      setTestState({
        status: "error",
        message: "Could not reach that address. Check the IP, port and Wi-Fi.",
      });
    }
  };

  const handleSave = (e) => {
    e.preventDefault();
    const saved = setBackendUrl(value);
    if (onSaved) onSaved(saved);
    onClose();
  };

  return (
    <div
      className="settings-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label="Backend settings"
      onClick={onClose}
    >
      <div className="settings-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="settings-handle" aria-hidden="true" />
        <h2>Backend connection</h2>
        <p className="settings-help">
          Enter the address of the machine running AgenticSeek. On a phone this
          must be a LAN address, not localhost.
        </p>

        <form onSubmit={handleSave}>
          <label className="settings-label" htmlFor="backend-url">
            Backend URL
          </label>
          <input
            id="backend-url"
            className="settings-input"
            type="url"
            inputMode="url"
            autoComplete="off"
            autoCapitalize="none"
            spellCheck="false"
            placeholder="http://192.168.1.50:7777"
            value={value}
            onChange={(e) => setValue(e.target.value)}
          />

          <p className="settings-hint">
            Default: <code>{getDefaultBackendUrl() || "(none)"}</code>
          </p>

          {testState.status !== "idle" && (
            <p className={`settings-test settings-test-${testState.status}`}>
              {testState.message}
            </p>
          )}

          <div className="settings-actions">
            <button
              type="button"
              className="settings-button secondary"
              onClick={handleTest}
              disabled={testState.status === "testing"}
            >
              Test
            </button>
            <button type="submit" className="settings-button primary">
              Save
            </button>
          </div>
        </form>

        <button
          type="button"
          className="settings-close"
          onClick={onClose}
          aria-label="Close settings"
        >
          Close
        </button>
      </div>
    </div>
  );
}
