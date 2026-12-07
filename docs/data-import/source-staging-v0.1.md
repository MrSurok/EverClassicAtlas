# Source staging v0.1 — 30.11.2026

The accepted Android scaffold is unchanged. The source-stage data bundle is stored in the private ChatGPT project library `/everquest II/atlas-mobile/`, not in GitHub; it is larger than the normal GitHub single-file limit.

- `EverClassic_Atlas_Data_Converter_v0.1.zip` — SHA256 `6b1ad4531dfe269116c5f10d82b8f1cbe64711343f9b37460f9249375a9d0eaf`.
- `EverClassic_Atlas_Source_Data_v0.1.zip` — SHA256 `0910d2bc9c662dde3d29be618b6896b1f1fd7fe1adea037847aa2392869a1ef6`.
- `work/Atlas_Data_Import_Audit_v0.1.json` — SHA256 `d22bca8dbe03a61025d122fa6ddab5b87c4da980909e585d06b86a04e8849dd2`.

Verified: 1,703 source files byte-identical; 431 map styles/frames; all frames bound (407 EQ2MAP, 24 GU34 Default exact path); 395 DDS conversions (389 unique PNG); 13,232 map objects; 12,658 Finder records; 13,158 UID occurrences; 12,082 matching links, 480 ambiguous. 275 TXT and 277 XML Body records, not unique articles; 146 conservative menu bindings. SQLite integrity OK and no FK violations. Five XML parsing failures retained as source bytes; one mixed-encoding TXT byte recovered without changing source. Final audit recovered from committed database after audit timeout; final converter clean full rerun not performed.

Next: original sprite style resolution, canonical map/POI/article entities, geography and world map hotspots, duplicate/cluster resolution, seam/floor calibration, search and compact runtime data export. No new APK or runtime integration in this step. Do not copy the staging database into the app as-is.
