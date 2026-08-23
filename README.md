# FA — Find Anonymity

Break the trail. On your schedule. Nothing leaves the device.

Your phone keeps an unbroken record of where it has been, because its radios never stop announcing
it. FA cuts that record into pieces. On intervals you define, it switches Wi-Fi, mobile data,
airplane mode, Bluetooth and location off and back on, so the continuous trail becomes a series of
gaps you control. It can reboot the device on a timer, show you exactly what is being transmitted,
and — under duress — lock the phone behind a password nobody can force out of you.

Built for people who want their movement profile to be their own decision: journalists, activists,
travellers, and anyone who would rather not be continuously locatable by default.

## Status / License

Open-source software licensed under the **GNU General Public License v3.0**. The full text is in
[LICENSE](LICENSE).

## Support the project

- **Ko-fi:** https://ko-fi.com/eversorhn
- **PayPal:** https://paypal.me/FAMarco
- **Bitcoin:** `bc1qv92c3eyeqvhgfnez7spfd7v2aytkhpshsl65yv`

## Local first / private by design

FA has **no internet permission at all**. There is no account, no telemetry, no analytics, no cloud
component and no mandatory setup beyond granting the privileged access it needs to control your
radios. Everything it does happens on your device, and everything it stores stays there.

Be clear-eyed about the boundaries, because they matter more than the marketing:

- **Mobile data off is not modem off.** The modem stays registered with your carrier, so the network
  still knows your approximate location and can page the device. Only airplane mode — or removing
  the SIM — powers it down. Use airplane mode as the main switch when you want the device dark, and
  the individual toggles to cut traffic and save battery.
- **Airplane mode can be bypassed.** Android lets Wi-Fi, and on some systems mobile data, run on top
  of airplane mode. FA warns you when that is happening.
- **Gaps, not silence.** When a window reopens, queued traffic flushes at once. The goal is to break
  the continuous trail, not to reach zero emissions.
- **Software, not a hardware kill switch.** No app can guarantee nothing is transmitted. For
  high-risk situations, use a Faraday bag or remove the SIM.
- FA controls radios, not individual apps. Pair it with a firewall if you want per-app control while
  staying online.

## Official source

Author: **eVersor-HN** (Marco Aurelio Fattizzo)
Official repository: **https://github.com/eVersor-HN/FindAnonymity**

Releases published anywhere else are not ours.

## Download / Install

1. Download the signed APK from the [latest release](../../releases/latest).
2. Verify it against the SHA-256 hash published in that release.
3. Install it.
4. Open Setup and grant root or Shizuku access.

**Updating:** FA has no auto-update, by design — it has no network access. Download the newest
signed APK and install it over the old one; the signing key is unchanged, so it updates in place.
Settings → Updates opens the releases page for you.

## Verify authenticity // SHA-256

Every published release lists the SHA-256 hash of each asset. Check the file you downloaded against
that hash before installing it — a mismatch means the file is not the one we published.

```bash
sha256sum FindAnonymity-0.3.5.apk
```

```powershell
Get-FileHash FindAnonymity-0.3.5.apk -Algorithm SHA256
```

## Features

**CONTROL**
- Schedule Wi-Fi, mobile data, airplane mode, Bluetooth and location independently, or set all of
  them at once.
- Repeating cycles from seconds to years, or clock schedules with on and off times on the weekdays
  you pick — including windows that cross midnight.
- Always on, always off, or left alone: every radio, your choice.
- Timed reboots that return the device to its locked, encrypted-at-rest state.

**PRIVACY**
- No account, no telemetry, no network access.
- Everything runs and stays on the device.
- A live transmission monitor shows the byte rates actually leaving the device, the real state of
  every radio, and the established outbound connections — including traffic that escapes while you
  believe the device is dark.

**DURESS DEFENSE**
- An optional panic-lock: rapid presses of the power button instantly replace your lock-screen
  password with a long random string you have backed up elsewhere, and lock the device.
- Keeps working even if FA itself is stopped or killed, and is restored after a reboot.
- Arming requires two deliberate typed confirmations and a verified current credential, so it cannot
  arm by accident or into a state where it would fail.

**CLARITY**
- Live countdown to the next change, in the app and in the notification.
- 15 languages with full right-to-left support.
- A cold cyberpunk-corpo terminal interface.

## System requirements

- **Android 12 (API 31)** or newer.
- A privileged backend: **root** (Magisk, KernelSU) or **Shizuku**.

| Capability | Root | Shizuku |
|---|:---:|:---:|
| Wi-Fi, data, airplane mode, Bluetooth, location | ✅ | ✅ |
| Timed reboots | ✅ | ✅ |
| Panic-lock | ✅ | ⚠️ experimental |

Root enables everything and is the recommended backend for the panic-lock. Under Shizuku the
panic-lock is experimental: changing the lock-screen password is not dependable on every device, and
protection ends at reboot without restoring itself. Test it on a spare device before relying on it.

## Build from source

Requires a JDK 17+ toolchain and the Android SDK (API 36).

```bash
git clone https://github.com/eVersor-HN/FindAnonymity.git
cd FindAnonymity
./gradlew assembleDebug
```

The installable debug APK lands in `app/build/outputs/apk/debug/`.

For a signed release build, create a gitignored `keystore.properties` in the project root pointing at
your own keystore, then run `./gradlew assembleRelease`:

```properties
storeFile=keystore/your-release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Without `keystore.properties` the release build stays unsigned.

## Security / privacy notes

These are the trust assumptions worth knowing before you rely on FA:

- **No plaintext credentials at rest.** While the panic-lock is armed, its secrets live only in the
  watcher's memory; the on-disk copies are shredded and removed the moment it starts.
- **Restoring protection after a reboot.** A reboot — including FA's own scheduled one — ends the
  watcher, so FA restores it at boot from encrypted, device-bound, app-private copies of the
  credentials. These are cleared when you disarm. If they are missing, or privileged access is
  unavailable, FA does not touch your password: it disarms and tells you, rather than leaving you
  believing you are still protected.
- **A stale credential cannot lock you out.** If a panic had already rotated your password, the
  stored credential no longer matches, so a later trigger simply does nothing until you reconfigure.
- **Real lockout risk remains.** The panic-lock sets a genuinely random password. If you lose your
  external backup of it, you can be permanently locked out of your device, including possible data
  loss. Test on a spare device first.
- The next password is generated from a cryptographically secure random source.
- **FA makes no network requests.** The only privileged actions it takes are the documented system
  commands it runs on your behalf.
- Some manufacturers restrict background apps beyond Android's own limits. If automation stops
  unexpectedly, allow FA to autostart in your system settings.

## License

[GNU General Public License v3.0](LICENSE) © Marco Aurelio Fattizzo (eVersor-HN).
