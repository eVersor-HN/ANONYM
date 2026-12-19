# Changelog

## 0.3.5 — 2026-08-23

### Added
- Schedules support windows that cross midnight, such as 22:00 to 06:00.
- Panic-lock screen shows whether its watcher is running.
- Notification reports when protection cannot be restored after a reboot.
- Countdowns show days on long cycles.

### Changed
- Translations cover every screen in all 15 supported languages.
- Panic-lock verifies the current lock-screen credential before arming.
- Notification access is requested when automation starts, not on first launch.
- Accessibility support is broader, loading and error states are clearer, and touch targets are larger.
- Encrypted storage for the stored panic credentials is strengthened.

### Fixed
- Panic-lock no longer arms into a state where it fails silently.
- Transmission monitor keeps session totals and 60-second history on device rotation.
- Leak warning in the transmission monitor no longer flickers.
- Status notification stays readable when no rule is active.

## 0.3.4 — 2026-08-20

### Changed
- App draws edge to edge behind the system bars.

### Fixed
- Rule rows show a compact status so the countdown is not cut off on narrow screens.

## 0.3.3 — 2026-08-20

### Changed
- Arming the panic-lock requires two typed confirmations to prevent accidental triggering.

## 0.3.2 — 2026-08-20

### Changed
- Dashboard title bar shows the app name only.

## 0.3.1 — 2026-08-20

### Changed
- Dashboard fits a single portrait screen without scrolling, with a compact mode on shorter displays.

## 0.3.0 — 2026-08-20

### Added
- Transmission monitor shows live sent and received byte rates, a 60-second history, radio states and established outbound connections.
- Warning when traffic leaves while Wi-Fi and mobile data are both off.
- Warning when airplane mode is bypassed.
- Note explains why mobile data off differs from the modem being off.

## 0.2.3 — 2026-08-20

### Fixed
- Backend status reflects the selected backend.

## 0.2.2 — 2026-08-20

### Added
- Bluetooth and location as scheduled radios.

### Changed
- Root access is recovered automatically after it is granted.
- Granted permissions are reflected immediately in the interface.

## 0.2.1 — 2026-08-19

### Added
- Clock schedule mode with on and off times on selected weekdays.

## 0.2.0 — 2026-08-19

### Added
- Bulk rule that sets all radios at once.
- Stop-automation action in the notification.
- In-app update check, about screen and tutorial.

### Changed
- Interface is redesigned for OLED displays, with tappable rule rows and a responsive layout.
- Forced reboots keep running when the app is stopped.

## 0.1.2 — 2026-08-19

### Added
- Experimental panic-lock support without root via Shizuku.

### Changed
- Download size is reduced.

## 0.1.1 — 2026-08-19

### Added
- Panic-lock is restored automatically after a reboot, with credentials kept encrypted while armed.

## 0.1.0 — 2026-08-19

### Added
- Scheduling of Wi-Fi, mobile data and airplane mode on and off, with timed reboots and an optional panic-lock.
- Translations in 15 languages.
