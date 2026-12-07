# Android 6 (API 23) — Stage18 compatibility and acceptance

Source: Atlas_API23_Compatibility_Handoff_2026-12-02.zip (Stage13), integrated selectively into Stage18 in 39977b8059a80e0350b7ff58349df4e532263a95. CI changes: 741b158898758a69c6543d2d684d987de86b4dd3.
minSdk 23; compileSdk 35; targetSdk 34; versionName 0.9.3; versionCode 14. Do not alter release signing keys or rewrite signed historical releases.
Status: implementation integrated; seven synthetic JVM parser tests passed; real APK, lint, device/emulator, and update chain acceptance pending.

## Mandatory acceptance before claiming Android 6 support
- Run Android lint and resolve NewApi failures without blanket suppression; verify merged manifest and dependencies.
- Assemble debug and independently verify release APK, v1/JAR signature for API23 and modern signature schemes. Confirm minSdk from APK itself. Use existing signing identity.
- On API23: fresh installation, bundled SQLite initialization, restart, offline search (including Cyrillic FTS4), POI and UNDER, cluster picker, floor switching, transitions, both design profiles, marks, favorites, tasks, notes, backup and restore. Check sqlite_version(), integrity_check, foreign_key_check, FTS MATCH, component importer, update rollback, logcat. Repeat on API24 and a current Android.
- Test HTTPS and certificate trust against actual update server, pinned P-256 signed manifest, digest/size checks, download/cancel/resume, scheduled jobs and notification behavior on API23. Never disable TLS/hostname validation.
- Test API23 global unknown-source installation setting and user-facing instructions if blocked; API26+ per-app setting remains unchanged.
- Verify API23 to subsequent API23 APK upgrade, preservation of personal data and rejection of invalid signature, downgrade, tampered APK and incompatible API. Test compiled manifest parser on real APK and malformed archives; fail closed, no remote metadata substitution.
- Set min_android_api=23 in new signed release manifests only once actual release APK is validated. Existing API24 releases remain unchanged.

## HD map stage (required before integrating high-resolution maps)
Current full-image decode and eager composite loading are not sufficient for HD on low-memory devices. ARGB_8888 4096x4096 requires 64 MiB, 8192x8192 requires 256 MiB before copies; 512x512 requires 1 MiB.
- Separate logical map coordinates from raster dimensions. Preserve all POI/transition/user mark coordinate identities and floor calibration.
- Use tile/LOD manifest and load only visible 512x512 tiles asynchronously off the UI thread.
- Byte-budgeted LRU; initial cap min(32 MiB, heap/8), low-RAM starting budget 8 MiB subject to device testing.
- Do not recycle bitmaps used by active render frames. Release on map close/switch and trimMemory. Decode previews with bounds and inSampleSize.
- Validate horizontal composite seams, zoom and floor switching on low-RAM API23 hardware/emulator. Avoid loading all floors or full HD maps concurrently.
- Existing graphics registry uses PNG hash paths; WebP or alternative formats require separate registry and compatibility work.
This section is an implementation requirement, not a claim that tiled rendering already exists. Do not ship HD assets with the current eager full-image decoder.

