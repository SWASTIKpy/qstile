# Security Policy

## Reporting a Vulnerability

If you discover a security or privilege issue (for example, an unintended exported component or unsafe intent launch), please report it privately via **GitHub Security Advisories** (`Security` tab → `Report a vulnerability`) rather than posting exploit details in a public issue.

## Security & Privacy Model

- **Offline-only:** This app does **not** request `android.permission.INTERNET` and sends zero telemetry, analytics, or crash reports anywhere.
- **No Accessibility Service:** Does not declare or bind any `AccessibilityService`, keeping banking and UPI apps (GPay, PhonePe, Paytm, BHIM, etc.) unaffected.
- **No Root / No ADB:** Uses standard Android APIs plus ColorOS's normal-level `LAUNCH_FOR_EXPORT` permission.
- **Backup disabled:** `android:allowBackup="false"` prevents local preferences or state from being copied into cloud/ADB backups.
- **Protected system bindings:**
  - All 4 `TileService` components require `android.permission.BIND_QUICK_SETTINGS_TILE`.
  - `RingerPrivilegeListenerService` requires `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` and leaves all notification callbacks empty.
  - `CaffeineWakeService` is `android:exported="false"`.
- **Intent safety:** External settings launches verify both intent resolution and required permissions via `TileIntents` before invoking `PendingIntent` (`FLAG_IMMUTABLE`).

## Verifying Release APKs

Always verify the SHA-256 checksum listed on the corresponding GitHub Release page before installing:

```bash
# macOS / Linux
shasum -a 256 QSTile-release.apk
# or
sha256sum QSTile-release.apk
```

Official releases are signed with the same release certificate across versions so updates install cleanly in-place.
