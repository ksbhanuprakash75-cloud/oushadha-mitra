# Project status

Development build for evaluation with non-clinical data. Release approval and on-device validation are pending.

## Implemented

- Android Studio project, Gradle wrapper, native Compose screens, Hilt, Room v2, DataStore and offline manifest.
- Onboarding, patient creation and renaming, medicine creation, editing and archiving, photos, dashboard, daily schedule, date browser, intake corrections, stock ledger and private report export.
- SAF import, text extraction, labeled-template parser, manual verification, PDF rendering, search, zoom, pan, automatic match coordinates and saved editable rectangles.
- Explicit schedule preview and confirmation, interval and wall-clock rules, recurring and one-time reminders, snooze, bounded repeats, recovery and diagnostics.
- Family recording and preview, default and medicine-specific assignment, custom tone, Media3 alarm service, fallback audio, private notifications and optional app lock.
- English, Kannada and Hindi navigation and common controls. Dark mode, large buttons and system font scaling.
- Non-clinical PDF, JVM suite, Android test sources, architecture notes, setup and release guide, device checklist.

## Known limitations and decisions

- This build has no clinical validation. Alert timing, reboot, recording, actual Android UI, accessibility, data migration, lock and device power behavior need real-device tests. No connected Android target was available.
- The selected toolchain targets API 36 and pins compatible versions. Newer dependency and tool versions exist. A production dependency review and upgrade pass remain.
- Localization is partial. Detailed explanations, recurrence choices, statuses, some actions, errors and notifications still use English. Optional Kannada speech synthesis and OCR are absent.
- Automatic reading targets single-record English key/value templates. No general handwriting or table interpretation. Use manual entry for unsupported layouts and repeat verification per medicine. Search is limited to simple text runs with reliable coordinates. Rotated or complex text may require manual boxes. Verify all highlights visually. A selected page is rasterized to a maximum long edge of 2000 pixels. Portrait/landscape ratios outside 0.2–5 are rejected. Import limits are 12 MiB, 80 pages and 300,000 extracted characters. The inline source panel displays the first 30,000 characters.
- A medicine has one active plan at a time. Plans require an inclusive end, span at most five years and must contain fewer than 10,000 computed times. Already-taken skips the first instant. Preview lists the first 20 future times. Very large histories can require tuning. Unsaved drafts can be lost on process death.
- One shared alarm dispatches simultaneous records. Each has a separate notification, with one active audio stream. Opening the app or an action can require unlock. Audio runs for up to one minute per alert. Full-screen access and playback depend on Android policy and settings. Missed and unconfirmed classification uses a fixed 30-minute window. Low stock is an in-app warning at five dose units or fewer. No dedicated low-stock push.
- Calendar is a day browser. Reports cover rolling 7 and 30 days. No standalone patient deletion or per-document purge. Renaming a profile leaves existing snapshots intact. Archiving retains history. Delete all local data clears the sandbox, including orphaned attachments.
- Optional lock uses Android biometrics or credentials on API 30+. Storage uses Android sandbox and device encryption without an additional app-specific Keystore encryption layer. Exports are unencrypted. A security and accessibility review is required before distribution.
- Android tests cover the practice PDF, Room reopen, highlights, permission checks, scheduling calls, duplicate confirmation, correction and activity recreation. Hardware audio, delivery, actual cancellation, notification interaction and true process death still need verification. See DEVICE_CHECKS.md.

## Build verification

- Gradle wrapper 8.13 with JDK 17 successfully assembled debug and instrumentation APKs and completed testDebugUnitTest and lintDebug.
- 21 JVM tests passed with zero failures or skips. Android lint reported 0 errors, 28 warnings. Warnings include dependency versions, KTX suggestions and third-party Bouncy Castle trust-manager findings in the PDF dependency.
- Android SDK apksigner verified both APKs. The debug APK targets SDK 36 with minimum 26. The packaged permissions include neither INTERNET nor ACCESS_NETWORK_STATE.
- ADB returned an empty device list. Instrumentation execution, emulator and hardware tests, production signing and release testing remain pending.
