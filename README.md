# Oushadha Mitra

Offline Android reminder app for API 26–36. This is a development build. Validate on the intended devices before relying on alerts. The app offers no medical advice. A confirmation is a user report and cannot verify consumption.

## Open and build

Open this directory in Android Studio Narwhal or a compatible newer version. Use JDK 17, Android platform 36, platform tools and Build Tools 35.0.0. Set ANDROID_HOME or use the SDK location Android Studio creates in local.properties. The Gradle 8.13 wrapper downloads the build tool and Maven dependencies on the development computer. The installed application has no Internet permission.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use gradlew.bat on Windows. Run connected tests only on a disposable test profile because they exercise the app's alarm registration. For release, increment the version fields in app/build.gradle.kts, review the checklist and limitations, and run the full test suite. Use Android Studio's Generate Signed Bundle or APK wizard with a privately managed release key. Keep signing material outside source control. Verify the release APK with Android SDK apksigner verify --verbose. Review Play restrictions on exact alarms, full-screen intents and foreground services before distribution. Never ship the debug key or debug APK to patients.

## Try the non-clinical example

1. Copy [practice.pdf](app/src/androidTest/assets/practice.pdf) to Downloads on a test device. Select a language, review permission guidance and create Demo Profile.
2. Open Import PDF and select the local copy. Inspect both pages, compare extracted fields, explicitly select the patient and check dates. On wide screens the document sits beside the form. On phones scroll past the document to the fields.
3. The example moves a paper token. For a test, enter current test dates and a future local time. Review the preview before confirming. To try playback immediately, open Settings → Alarm diagnostics → Test alarm now.
4. In Medicines open the prescription, search for paper token, and save a match in Edit highlights. For scans, label the rectangle, choose Draw rectangle and drag across the page. Redraw replaces an existing rectangle. Use the same document again from Import PDF to enter another medicine.
5. Under Settings → Family recordings save a short recording. Choose it as default or assign it in the medicine form. Select Voice or Both in playback settings. Stop sound silences current playback. It does not record intake.
6. Check History for reported outcomes and missed reminders. Export only to trusted local storage. Android's document picker can also display third-party providers. The app cannot control how an external provider handles a file.

## Input conventions

The parser accepts a single labeled record with one English key per line followed by a colon. See the example for Patient, Medicine, Dosage, Frequency, Start, End, Times, Duration, Food and Instructions. Other keys include Interval minutes, Dates, Weekdays and Offset minutes. Repeated fields require manual review. Enter explicit start and inclusive end dates in YYYY-MM-DD. Duration is displayed as source information and never converted into an end date automatically. Times use 24-hour HH:mm with commas between entries.

- Once uses one timestamp on the start day. Weekly uses the start weekday.
- Daily accepts multiple clock times. Weekdays uses ISO weekday numbers 1 through 7. Dates takes a comma-separated list of dates within the range.
- Interval uses one clock anchor and a positive number of elapsed minutes. An eight-hour interval is 480 minutes. The anchor remains an instant across zone changes.
- Event uses verified daily event clock times plus a signed offset in minutes. A recurring meal time is never assumed. The date bounds apply to event dates.
- Already taken omits the first computed time. It creates no intake record or stock deduction. Review future entries, including any offsets crossing midnight.

See [architecture](ARCHITECTURE.md), [project status](PROJECT_STATUS.md) and [device checklist](DEVICE_CHECKS.md).
