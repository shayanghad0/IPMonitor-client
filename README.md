# IP Monitor

Android app (Java + WebView UI) that watches your public IP, alerts you when it changes, and can enforce country-based firewall rules or route selected apps through an integrated no-root VPN.

**Package:** `dev.mint.ipmonitor.release` · **Version:** 1.7.1 (versionCode 11) · **Requires:** Android 8+

## Features

- **IP monitoring** — checks your public IP via `ipwho.is`, notifies on every change, keeps the last 100 records with approximate location and country.
- **Root firewall rules** — allow/deny target apps by IP change, restricted-country alerts, and blocking by ISO country codes.
- **Integrated VPN (no root)** — two tunnel engines behind one `VpnService`:
  - **WireGuard** — userspace tunnel via vendored `libwg-go`, full-tunnel profile validation.
  - **Xray** — `vless://`, `vmess://` and `trojan://` share links (TCP/WS/gRPC/HTTPUpgrade/XHTTP/REALITY), with an exit probe that fails closed.
- **Server pool** — import subscriptions (HTTPS) or multi-link/base64/JSON/Xray/WireGuard files, ping servers, switch live without dropping the fail-closed path. Up to 32 subscriptions / 500 servers, stored AES-GCM encrypted with an Android Keystore key.
- **Offline UI** — the whole interface (HTML/CSS/JS/fonts/globe/flags) is served from APK assets; first paint needs no network. Persian (RTL) and English.
- **Notification control** — ongoing VPN notification with a one-tap **Disconnect** action, connection session timer, language-aware text.

## Architecture

| File | Role |
|---|---|
| `Main.java` | Activity; loads the UI through `UiClient`, exposes the `App` JS bridge |
| `UiClient.java` | Serves every WebView request from APK assets (`appassets` origin) |
| `Monitor.java` / `Guard.java` / `Policy.java` / `Rules.java` | IP polling, firewall enforcement, country policy |
| `Wire.java` | `VpnService`: TUN setup, fail-closed blocking, shutdown/probe cancellation |
| `XEngine.java` / `ExitProbe.java` / `ProxyProfile.java` | Xray core lifecycle, share-link parsing, exit verification |
| `Catalog.java` / `Servers.java` / `Vault.java` | Server pool, serialized tasks, encrypted persistence |
| `assets/` | `index.html` + `app.js`/`app.css`, fonts, globe data, 257 flag SVGs |
| `vendor/` | Unmodified WireGuard (`config.jar`, `libwg-go.so`) and Xray (`xray.jar`, `libgojni.so`) binaries |
| `build.cjs` | Full build: aapt → javac → d8 → zipalign → apksigner (release keystore required) |

## Building

Windows 10/11, x64. Requires JDK, Android SDK build-tools, and a release keystore.

```bat
Build-Release.bat
```

The keystore is read from `%USERPROFILE%\.ipmonitor\IPMonitor-Release.p12` (or prompted); the password is passed via environment only and never stored. Output: `IPMonitor-1.7.1-Release.apk`. `Build-APK.bat` delegates to the same path. Set `IPMONITOR_KEYSTORE` / `IPMONITOR_SIGN_PASS` to build from the CLI with `node build.cjs`.

## Tests

```bash
bash tests/disconnect/run.sh   # VPN lifecycle + notification action (JVM, Android stubs)
bash tests/startup/run.sh      # asset serving against the built APK
python tests/ui.py             # optional Playwright UI tests (pip install playwright)
```

Plain-assert mains for parsing/policy logic live in `tests/RuleTest.java`, `tests/PolicyTest.java`, `tests/ProfileTest.java`, `tests/ProxyTest.java`, `tests/CatalogTest.java`. Pre-generated globe/geodata outputs come from `tools/` and never need regeneration to build.

## Security notes

- No bundled servers, accounts or telemetry; import links and subscription URLs are treated as secrets.
- Configs are kept in app-private storage, AES-GCM encrypted (Keystore key).
- WebView debugging is disabled, CSP restricts the UI to same-origin assets, file/content access is off.
- Country verification is best-effort: probes can pass before TUN is up or between checks — test with a non-sensitive app first.

## Licenses

Source code of this repository: see repository owner.

Bundled third-party components (full texts and attributions in `vendor/`, `assets/`):

- **WireGuard Android tunnel library** — Apache 2.0
- **Xray-core** — MPL 2.0; **AndroidLibXrayLite** — LGPL 3.0
- **DM Sans & Vazirmatn** (Fontsource) — SIL OFL 1.1
- **flag-icons** (lipis) — MIT
- **Natural Earth** geography (coastlines, populated places) — public domain

#  Project Info

**Release channel:** Production
**Developer:** Shayan Ghadamian, Real-Tordix (Taha AslanZadeh)

---

### Screenshots

<table>
  <tr>
    <td align="center"><img src="https://github.com/user-attachments/assets/2efad6f8-e4d0-4563-9ff5-9b853db1077d" width="220" alt="Screenshot 1" /></td>
    <td align="center"><img src="https://github.com/user-attachments/assets/3eafe528-8ac4-4e5d-980d-86e40acab590" width="220" alt="Screenshot 2" /></td>
    <td align="center"><img src="https://github.com/user-attachments/assets/9ad23a80-0aaa-4e04-a2c2-fabf89eb78fb" width="220" alt="Screenshot 3" /></td>
  </tr>
  <tr>
    <td align="center"><img src="https://github.com/user-attachments/assets/58792fb5-14af-4d9a-9286-96e72bf78fc9" width="220" alt="Screenshot 4" /></td>
    <td align="center"><img src="https://github.com/user-attachments/assets/0dcef880-9ed0-4b4a-a5ce-f093c63c5166" width="220" alt="Screenshot 5" /></td>
    <td></td>
  </tr>
</table>
