# ANONYM

Privacy scheduler for Android. Timed Wi-Fi, data, airplane, Bluetooth and location cycles, scheduled reboots, duress panic-lock. Offline, no account, no telemetry. GPL-3.0.

Version 0.3.5 · Android 12+ (root or Shizuku) · GPL-3.0 · active

## Download

https://github.com/eVersor-HN/ANONYM/releases/download/v0.3.5/ANONYM-0.3.5.apk

1. Download the APK.
2. Verify the hash (see Verify).
3. Allow installation from the browser or file manager if Android asks.
4. Open Setup and grant root or Shizuku access.

Updating: install the new APK over the old one; the signing key is unchanged and rules are kept. The app has no network access and does not update itself. Settings → Updates opens the releases page.

Release 0.3.5 is the last build under the old name FA. The renamed app uses a new application id: it installs next to FA and does not take over its rules. Disarm the panic-lock in FA before uninstalling FA; otherwise the rotated password stays with nothing left to restore it.

## Verify

```
ANONYM-0.3.5.apk
d51617f1f5a0203d46c744a220710b7c1c6eb13891fbf297f8175a3a68a17416
```

```
Windows: Get-FileHash .\ANONYM-0.3.5.apk -Algorithm SHA256
Linux:   sha256sum ANONYM-0.3.5.apk
macOS:   shasum -a 256 ANONYM-0.3.5.apk
```

The hash must match. Reference: release notes and SHA256SUMS.txt.

Signing certificate (SHA-256): `d35bd3c4f93c781853bfe7ae1d55dc64b477dbf6929dba908d19589730dc442a`. Android refuses updates signed with another key.

## Features

### Connectivity scheduler
- Wi-Fi, mobile data, airplane mode, Bluetooth and location controlled separately or together.
- Per radio: repeating cycle (for example on 1 minute every 3 minutes; seconds to years), clock schedule on selected weekdays including windows across midnight (22:00 → 06:00), always on, always off, unmanaged.
- Switching times are computed from wall-clock time against a fixed anchor; a delayed wake-up does not shift later switches.

### Timed reboots
- Reboot on an interval returns the device to the Before-First-Unlock state, where encryption keys are not in memory.
- Forced reboot per rule: runs from a detached privileged daemon that survives ANONYM being stopped. Root re-arms it on every boot; Shizuku fires it once.

### Panic-lock
- Rapid power-button presses (for example five within three seconds) replace the lock-screen password with a long random password backed up externally, then lock the device.
- Works when the app process is killed; restored after a reboot (root).
- Arming needs two typed confirmations and verification of the current lock-screen credential.

### Transmission monitor
- Byte rates with 60-second history, real state of every radio, established outbound connections.
- Warnings for traffic while Wi-Fi and mobile data are off, and for airplane mode bypassed by Wi-Fi or data.

### Interface
- Live countdown to the next change in the app and in the notification; automation stops from the notification.
- 15 languages with right-to-left support.

## Requirements

- Android 12 (API 31) or newer.
- Root (Magisk, KernelSU) or Shizuku (Wireless Debugging or Sui).

| Capability | Root | Shizuku |
|---|---|---|
| Wi-Fi, data, airplane mode, Bluetooth, location | yes | yes |
| Timed reboots | yes | yes |
| Panic-lock | yes | experimental |

Under Shizuku the panic-lock is experimental: changing the lock-screen password from a shell-uid process does not work on every device, and protection ends at reboot without re-arming.

## Privacy

- Network: none. The app has no internet permission.
- Permissions:
  - Wi-Fi state — read radio state.
  - Foreground service (special use) — run the scheduler.
  - Run at startup — restore rules and panic-lock after a reboot.
  - Notifications — countdown and controls.
  - Ignore battery optimisation — keep the scheduler running.
  - Interact across users — required by system commands run through root or Shizuku.
- Storage: rules and settings in app storage. Panic-lock credentials encrypted with Android Keystore, bound to the device, deleted on disarm. System backup and device transfer are disabled.
- No account, no telemetry, no analytics.

## Limitations

- Mobile data off is not modem off: the modem stays registered with the carrier, which knows the approximate location. Only airplane mode or removing the SIM powers it down.
- Android lets Wi-Fi, and on some systems mobile data, run on top of airplane mode; ANONYM warns when this happens.
- Queued traffic is sent when a window reopens. The result is gaps in the trail, not zero transmission.
- Software control only; no guarantee that nothing is transmitted. For high risk use a Faraday bag or remove the SIM.
- Radios only, no per-app control; combine with a firewall for that.
- The panic-lock sets a random password. Losing its external backup means permanent lockout and possible data loss. Test on a spare device first.
- While armed, the watcher holds its secrets in memory only; on-disk copies are shredded when it starts. If the stored credentials are missing after a reboot or privileged access is unavailable, ANONYM disarms and reports it instead of touching the password.
- After a completed panic the stored credential no longer matches; a later trigger does nothing until reconfigured.
- Some manufacturers stop background apps; allow autostart in the system settings if automation stops.

## Build

Requirements: JDK 17 or newer, Android SDK API 36.

```bash
git clone https://github.com/eVersor-HN/ANONYM.git
cd ANONYM
./gradlew assembleDebug      # app/build/outputs/apk/debug/
./gradlew assembleRelease    # needs keystore.properties, otherwise unsigned
```

`keystore.properties` in the project root (not committed):

```properties
storeFile=keystore/your-release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

## Architecture

- `app/src/main/kotlin/io/github/eversorhn/anonym/`:
  - `core/` — radio control, scheduling, privileged command execution (libsu, Shizuku)
  - `service/` — foreground service, boot receiver
  - `panic/` — power-button watcher, password rotation, credential storage
  - `data/` — rules and settings (DataStore)
  - `ui/` — Jetpack Compose
- `app/src/main/aidl/` — Shizuku user service interface.
- Application id `io.github.eversorhn.anonym`, minSdk 31.

## License

GPL-3.0. See LICENSE. Third-party components: THIRD_PARTY_NOTICES.md.

Support: Ko-fi ko-fi.com/eversorhn · PayPal paypal.me/FAMarco · Bitcoin bc1qv92c3eyeqvhgfnez7spfd7v2aytkhpshsl65yv
