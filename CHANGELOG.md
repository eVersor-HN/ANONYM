# What's New in ANONYM

Built forward. Tracked clearly. Newest first.

---

## 0.3.5 — 2026-08-23

- Every screen is now fully translated in all 15 supported languages.
- The panic-lock verifies your current lock-screen credential before arming, so it can no longer arm into a state where it would silently fail under pressure.
- The panic-lock screen shows whether its watcher is actually running, and the app now tells you when protection could not be restored after a reboot instead of leaving you to assume it survived.
- Schedules support windows that cross midnight, such as 22:00 to 06:00.
- Countdowns show days on long cycles, and the status notification stays readable when no rule is active.
- The transmission monitor keeps its session totals and 60-second history when you rotate the device, and its leak warning no longer flickers.
- Notification access is requested when you start automation, not on first launch.
- Broader accessibility support, clearer loading and error states, and larger touch targets throughout.
- Stronger encrypted-storage foundation for the stored panic credentials.

## 0.3.4 — 2026-08-20

- The app draws edge to edge and uses the full screen behind the system bars.
- Rule rows show a compact status so the countdown is never cut off on narrower screens.

## 0.3.3 — 2026-08-20

- Arming the panic-lock now requires two deliberate typed confirmations, so it cannot be triggered by accident.

## 0.3.2 — 2026-08-20

- The dashboard title bar now reads just "ANONYM".

## 0.3.1 — 2026-08-20

- The dashboard fits a single portrait screen without scrolling, with a compact mode on shorter displays.

## 0.3.0 — 2026-08-20

- New transmission monitor: live sent and received byte rates with a 60-second history, the real state of every radio, and the established outbound connections.
- Warns when traffic leaves while Wi-Fi and mobile data are both off, and when airplane mode is being bypassed.
- Explains why mobile data off is not the same as the modem being off.

## 0.2.3 — 2026-08-20

- Backend status now reflects the backend you selected.

## 0.2.2 — 2026-08-20

- Added Bluetooth and location to the scheduled radios.
- Root access is recovered automatically after it is granted.
- Granted permissions are reflected immediately in the interface.

## 0.2.1 — 2026-08-19

- New clock schedule mode: set on and off times on the weekdays you choose.

## 0.2.0 — 2026-08-19

- Redesigned interface for OLED displays, with tappable rule rows and a responsive layout.
- Set all radios at once with a single bulk rule.
- Forced reboots keep running even if the app is stopped.
- Stop automation directly from the notification.
- Added in-app update check, about screen and tutorial.

## 0.1.2 — 2026-08-19

- Much smaller download.
- Experimental panic-lock support without root, via Shizuku.

## 0.1.1 — 2026-08-19

- The panic-lock is restored automatically after a reboot, with its credentials kept encrypted while armed.

## 0.1.0 — 2026-08-19

- First release: schedule Wi-Fi, mobile data and airplane mode on and off, with timed reboots and an optional panic-lock.
- Available in 15 languages.
