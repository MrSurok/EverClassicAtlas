# Stage19 placeholder pruning

Source evidence: Actions 47105672009. map_nomap.dds has 62 source frame references, map_blank.dds has 1. Both have registry entries, no runtime map/sprite references. Strict graphics audit rejects either in every runtime drawing table. Only source registry metadata remains; original bytes remain in repository history and source archives.

New generation 488f53b789e1c2b3fd4200ba70f62214, manifest SHA-256 488f53b789e1c2b3fd4200ba70f62214a5a3f5d409c29bf76ba2b57c431a0d7d, 78073 bytes, 383 ordinary PNGs. Prior HD generation c2d6f7a590ce4f10af068cfbbf2c31dd and 385-entry manifest remain verifiable; original Stage17 manifest retained. HD tiles, POI, database and user data unchanged. Clean install uses new generation. Existing generation upgrade follows existing backup/recovery guards; no automatic deletion of rollback data.

Correction: Actions 47108950063 found runtime_map_instance rows pointing at map_nomap. These remain as zone identities, not renderable maps. CatalogIndex and ContentDb filter exact placeholder paths; bitmap rejects them. Direct navigation, search, POI, favorites and transitions use native missing-map handling. Audits permit these exact omitted paths only in runtime_map_instance and source metadata, never in composite/overlay/sprite drawing resources.
