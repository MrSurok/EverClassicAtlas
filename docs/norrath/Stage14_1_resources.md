# Stage14.1 — pilot resource preparation
Actual registry CI run 47413751407 succeeded.
Pilot artwork extracted byte-for-byte from Stage13.11, hashes and dimensions verified locally:
- norrath_world.png: 2661593 bytes, 1448x1086, SHA256 7e4684de0ff2ca0b9d28ae0569c852a07956d80f92c3677179e87ed6e1f4d024
- qeynos_region.webp: 248674 bytes, 1317x1194, SHA256 f639ade7ab9ece260a2a3b28770fd87dc4a80f642c7fe8fa440e38eb87d92a64
Prepared archive Stage14_1_pilot_assets.zip with repository-relative paths. Binaries not yet transferred to GitHub. Added Android resource probe adapter using existing canonicalMap/mapAvailable, and explicit pilot verification script. Resource failures remain unavailable rather than aborting the whole registry. The adapter is not yet wired to UI nor Android-tested. No technical maps included. All links remain disabled.
