# Using AgenticSeek from Android

There are two mobile clients in this repository:

| | What it is | Install |
|---|---|---|
| **PWA** | The existing web frontend, made installable and mobile-friendly | Open it in Chrome and add it to your home screen |
| **Native app** | A Kotlin / Jetpack Compose app in `android/` | Build it in Android Studio |

Both are **clients**. The agents themselves keep running on your computer —
they need Python, Docker, an LLM, a headless browser and filesystem access, so
nothing is executed on the phone. Your phone sends a prompt and shows the
result.

---

## 1. Make the backend reachable from your phone

Put the phone and the computer on the **same Wi-Fi network**, then find your
computer's LAN address:

```bash
# Linux
ip -4 addr | grep inet | grep -v 127.0.0.1

# macOS
ipconfig getifaddr en0

# Windows
ipconfig
```

You want something like `192.168.1.50`. The backend already listens on
`0.0.0.0:7777` (see `api.py` and the `backend` service in
`docker-compose.yml`), so it accepts connections from the network — no change
needed.

Start the services as usual:

```bash
./start_services.sh full
```

Check it from the phone's browser first:

```
http://192.168.1.50:7777/health
```

You should see `{"status":"healthy","version":"0.1.0"}`. If you don't, it is
almost always one of:

- the phone is on a different network (guest Wi-Fi, or mobile data);
- a host firewall is blocking port 7777;
- client isolation is enabled on the router.

---

## 2. The PWA

Serve the frontend as usual (`http://<your-ip>:3000`), open that address in
Chrome on the phone, then use the **gear icon → Backend connection** to enter
`http://192.168.1.50:7777` and press **Test**, then **Save**.

The backend address is stored on the device, so it survives reloads. This
matters because the address can only be known at runtime — the build-time
`REACT_APP_BACKEND_URL` is useless to a phone that cannot reach the host's
`localhost`.

### About "installing" it

A full standalone install (its own icon, no browser chrome) requires a
**service worker**, and browsers only register service workers in a *secure
context*: HTTPS, or `localhost`. Over plain `http://192.168.x.x:3000` the
worker will not register, and Chrome offers only **"Add to Home screen"**,
which creates a shortcut that opens in the browser.

Everything else still works. If you want the real standalone install, serve the
frontend over HTTPS — for example behind a reverse proxy with a certificate
from your own CA, or through a tunnel such as Cloudflare Tunnel or ngrok. Once
the page is served over HTTPS, Chrome will offer a proper **Install**.

---

## 3. The native Android app

> **This app has not been compiled.** It was written in an environment with no
> Android SDK, so it ships as source. Expect to fix small build issues on the
> first run, and please report them.

```
android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradlew
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/agenticseek/app/
        │   ├── MainActivity.kt
        │   ├── data/        # OkHttp client, settings storage
        │   ├── service/     # foreground service for long runs
        │   └── ui/          # Compose screens + ViewModel
        └── res/
```

Build it:

1. Open the **`android/`** folder in Android Studio (not the repository root —
   it is a self-contained Gradle project).
2. Let Gradle sync; it downloads the Android Gradle Plugin and SDK components.
3. Run on a device or emulator, or `./gradlew assembleDebug` for an APK at
   `app/build/outputs/apk/debug/`.

On first launch it asks for the backend URL and will not proceed without one,
because there is no default that could ever be correct for a phone.

### Notes on the implementation

- **Cleartext HTTP is explicitly allowed** via
  `res/xml/network_security_config.xml`. Android blocks plaintext HTTP from API
  28 onward, so without it every request to `http://192.168.x.x:7777` fails
  with `CLEARTEXT_COMMUNICATION_NOT_PERMITTED`.
- **`POST /query` uses a 30-minute read timeout.** It blocks for the whole
  agent run; OkHttp's 10-second default would abort anything non-trivial.
  Health and polling calls use a short timeout so they fail fast.
- **Progress is polled.** Because `/query` does not stream, the app polls
  `/latest_answer` every 3 seconds while the request is in flight, exactly as
  the web client does, de-duplicating replies by `uid`.
- **A foreground service runs for the duration of a task**, so the system does
  not kill the app (and drop the in-flight request) when you switch away.
- **Share action**: the toolbar share button sends the latest answer to any
  other app — handy for getting a screenplay off the phone.
