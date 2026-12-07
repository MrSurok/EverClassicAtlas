# Android UI v0.2 — 30.11.2026

Both approved deferred UI changes are now part of the current development baseline, not a future-version backlog.

Library archive: `/everquest II/atlas-mobile/EverClassic_Atlas_Android_Project_v0.2.zip`.
SHA-256: `295e800e3412ab8cacb1374bf3c79dee42d7cacc3fa241572064349c8375555e`.

- Replace `app/src/main/res/drawable-nodpi/main_background.png` with approved `desk/Atlas_Desk_Final.png` (1670×942; background darkened 50%, logo brightness retained as approved).
- Shared header home button in `MainActivity.java`: `nav_maps_normal` → `sys_home_normal`; destination 1 unchanged.
- Five density-specific `sys_home_normal.png` resources from `Atlas_Home_Icon_Patch.zip` added.
- Archive comparison confirmed exactly two changed and five added files; all other source entries byte-identical. ZIP integrity passed.

Use library Android Project v0.2 as baseline for integrating POI v0.2 and subsequent data. Original v0.1 preserved. The GitHub binary project archive has not yet been replaced; no new APK build has been run. Documentation commit only.
