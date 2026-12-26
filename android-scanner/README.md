# Smart Scanner, Android Alpha 0.1 (test build)

Built from `our-version/SMART-SCANNER-ALPHA-0.1-SPEC.md`.

Build: `gradle -p android-scanner :app:testDebugUnitTest :app:assembleDebug` (JDK 17, Android SDK 34, Gradle 8.9).
Or push to the `android-scanner` branch and download the `SmartScannerTest` artifact from the Actions run.

Differences from the spec: Java and plain Android views instead of Kotlin/Compose; offers are stored as JSON in
private app storage instead of Room; no Quick Settings tile. The app has no internet permission.

Permissions you grant by hand: notifications, notification access (and "Allow restricted settings" on Android 13+),
and Android's screen capture question at every scan.

Limits: some bank apps block screen capture or hide notification text; the parser reads English offer wording only
and every result needs checking.
