# AT-002 / AT-003 — HD handoff, 2026-12-03

> **Current status — 2026-12-03.** Read [completed work and applicability register](../work-applicability-register.md) before opening any task. Historical review notes below are not an active backlog. Six approved HD masters, 404 tiles and 1808 prepared POI/UNDER projections are integrated; Wailing Caves is deferred. No recalibration or old-raster alternative. CI 47122313250 succeeded. Device acceptance remains partial. Historical work_register.json remains an immutable input reconciliation record, not release approval or a task queue. Only reopen completed work for a concrete changed input, verified defect or explicit user request.


Target: `build/v0.9.3-test05`; baseline `cc6f66d2a2fe26ac2bc339c3c021055b8a652389`. Do not replace the source tree with Stage13/Stage17. Keep the existing SQLite, original EQ2MAP graphics, source IDs, credits, search, transitions and user database. Corrected explicit instruction (Dec 3): HD-only replacement in the final application; no original alternative. Existing review implementation described below is historical and not the target.

## State and decisions

The FULL handoff is authoritative for candidates and evidence, NOT for release approval. Its README and universal pipeline are preserved in this directory. `REJECTED_DO_NOT_USE` is excluded. No Norrath regional-world-map assets are included.

All seven candidate rasters have independent review packages in `app/src/main/assets/content/hd_review/<node>/`: `tiles/manifest.json` and 512px lossless LOD tiles, plus `review.json`. All use the existing generator and validator. `mapId=@review`, status `experimental`, logical bounds in **HD pixels**, exact Stage17 seed revision. These packages must NEVER be moved to the approved `content/hd/` path. HD pixels are not game/world coordinates. The original interactive map remains available and is the default until review passes. The new HD review view has pan/zoom, diagnostic Icons/UNDER/anchor-only rings and read-only title/UID selection. It cannot place marks, generate world coordinates, execute transitions or routes. Returning to the original does not change its viewport, POI, or personal state. An updated managed content generation must not use a stale review package.

## Reconciliation

| Node | Source rows | Matched Stage17 | Review points | Remaining |
|---|---:|---:|---:|---|
| antonica | 536 | 536 | 535 | 1 outside; artistic holdout P95 4.489px, independent landmarks |
| commonlands | 461 | 443 | 437 | 18 absent, 3 outside, 3 suppressed; artistic P95 3.473px |
| enchanted | 358 | 358 | 353 | 2 outside, 3 suppressed; local correction candidates preserved |
| feerrott | 275 | 273 | 273 | 2 absent; keep original local calibration; overlap P95 12.155px |
| rivervale | 136 | 136 | 136 | scale disagreement P95 56.568px; artwork edges and credits |
| varsoon | 74 | 74 | 74 | translation corrections not approved; overlaps P95 14.543/8.359px, diagnostic after translation 0.840/0.990px |
| wailingcaves | 0 | 0 | 0 | 45 current POI without HD projections; preliminary artwork only |
| total | 1840 | 1820 | 1808 | 20 absent from current database, 6 outside, 6 suppressed; 45 without HD projection |

Every source row was reconciled by stable ID, UID, object ID, style, layer and XYZ. All 1840 source projections were reproduced using source-to-HD matrices; numerical agreement is not geographic proof. Keep 20 absent entries in `projection_reconciliation.csv` (do not resurrect them). Out-of-bounds points are recorded, not clamped or moved. Current categories, titles and visibility govern review points. No original world or source coordinate is modified. Corrections to local world-to-source transforms remain evidence; do not apply them a second time to existing source anchors or assign their status `approved`. Transport routes were not reconstructed. Original credits remain in Stage17 registry; Anthony Phipps retained for Rivervale and Varsoon; verify remaining map-specific authors from originals before publication.

The detailed register `work_register.json`, individual matrix records, evidence CSV/JSON, and original source SHA manifest are included with the binary asset overlay. The immutable input archive SHA256 is `bec46632525efde3693482bc83eee6a203001c8e163a0427701666b02cba50ff`; SQLite SHA256 is `821687341a5e6753d41f9723d0aef418440865d3198b28acb21188f47e4eb0c2`.

## Build and verification

Use the current Git checkout, never unpack Stage17 over it. Apply the review overlay into checkout root (new paths only), or regenerate from the FULL archive:

```sh
python -m pip install Pillow
python tools/prepare_hd_review.py /path/to/EverClassic_Atlas_HD_Maps_FULL_2026-12-03.zip app/src/main/assets/content/atlas_content.sqlite /tmp/atlas-hd-overlay
python tools/verify_hd_review.py /tmp/atlas-hd-overlay app/src/main/assets/content/atlas_content.sqlite --handoff /path/to/EverClassic_Atlas_HD_Maps_FULL_2026-12-03.zip
# Copy only app/src/main/assets/content/hd_review and docs/hd-review-2026-12-03 from the generated overlay.
```

Both Python tools are designed for the existing generator/validator. No Python optimized mode for preparation. The optional resume cache is checked against metadata and validated. Resource validation must include all 418 tiles and all 1808 review points. With the source archive, full-resolution tiles are compared pixel-for-pixel against the selected masters. The 7 manifests remain experimental. The existing approved manifest gate is not relaxed. Do not copy source XML/DDS into the application or mutate `asset_manifest.json` (its content graph is unchanged).

## Acceptance and release gate

1. CI compilation, lint, test05 APK identity/signature remain mandatory; no device verification claimed.
2. Test all seven map entries on Android 6 and 14; open `HD?` review, pan/pinch/double-tap/reset, show/hide rings, check selection and original return. Test corrupted/missing package and generation change: original remains available.
3. Compare original and HD at independent landmarks, seams, roads, bridges, doors, heights, Icons and UNDER; record measured residuals. Use suggested pipeline thresholds (median <=1, P95 <=2 source px) only where applicable, plus critical features <=1 px. Do not confuse projection disagreement with ground truth.
4. Resolve per-map work from register; apply local calibration candidates only with verified independent evidence. For HD production use rectification into existing canonical logical coordinates or an explicitly verified two-way transform preserving user marks, route, transition, search focus and current map ID. Validate all source points, overlays, attribution, inverse transformation and original/HD switch.
5. Keep review status experimental until this gate passes. On future approved build, migrate as separate map representation under signed component/revision policy; stale seed assets must not be used with updated generation. No change to source data, trusted update keys or release signing as part of this task.

## Superseding user correction — HD-only final integration
The historical review implementation above is not accepted as the final user-facing map. Integrate the seven HD rasters into the full interactive canonical map pipeline, preserving stable IDs and coordinate semantics. Resolve outstanding calibration, including the 45 Wailing Caves points, before acceptance. Route catalog and all other entry points to the canonical HD page, remove duplicate legacy pages, selector and replaced raster assets from the distributable only after reference checks. Do not remove historical source archives or coordinate metadata. Missing/corrupt HD must fail validation rather than silently selecting legacy graphics. Verify seven catalog entries, legacy aliases, search focus, transitions, favorites, personal marks, restored state, and APK asset inventory. No runtime change or successful validation is claimed by this documentation update.
