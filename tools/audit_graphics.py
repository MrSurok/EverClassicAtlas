#!/usr/bin/env python3
"""Read-only verification of the bundled graphics contract."""
import hashlib
import json
import re
import sqlite3
import struct
from pathlib import Path
from hd_seed_inventory import replacement_paths, PLACEHOLDERS

def audit(root):
    root = Path(root)
    replaced = replacement_paths(root)
    rows = json.loads((root / "asset_manifest.json").read_text(encoding="utf-8"))
    listed = set()
    for row in rows:
        path = row["path"]
        if not path.startswith("graphics/"):
            continue
        if not re.fullmatch(r"graphics/[0-9a-f]{64}\.png", path) or path in listed:
            raise ValueError("Invalid or duplicate graphic: " + path)
        listed.add(path)
        data = (root / path).read_bytes()
        if len(data) != row["bytes"] or hashlib.sha256(data).hexdigest() != row["sha256"]:
            raise ValueError("Manifest mismatch: " + path)
        if data[:16] != b"\x89PNG\r\n\x1a\n\x00\x00\x00\x0dIHDR" or len(data) < 33 or min(struct.unpack(">II", data[16:24])) == 0:
            raise ValueError("Invalid PNG header: " + path)
    actual = {p.relative_to(root).as_posix() for p in (root / "graphics").rglob("*") if p.is_file()}
    if actual != listed:
        raise ValueError("Manifest/file inventory mismatch: " + str(sorted(actual ^ listed)))
    with sqlite3.connect((root / "atlas_content.sqlite").resolve().as_uri() + "?mode=ro", uri=True) as db:
        registered = {r[0] for r in db.execute("SELECT DISTINCT png_path FROM runtime_resource WHERE png_path IS NOT NULL AND png_path <> ''")}
        if registered != listed | replaced:
            raise ValueError("Resource registry mismatch: " + str(sorted(registered ^ (listed | replaced))))
        for table, column in (("runtime_map_instance","png_path"), ("runtime_composite_part","png_path"), ("runtime_graphic_overlay","png_path"), ("runtime_poi_sprite","sprite_png"), ("runtime_overview","png_path"), ("src_graphic","png_path"), ("runtime_supplemental_graphic","png_path")):
            refs = {r[0] for r in db.execute(f"SELECT DISTINCT {column} FROM {table} WHERE {column} IS NOT NULL AND {column} <> ''")}
            allowed = replaced if table in ("src_graphic","runtime_map_instance") else replaced - PLACEHOLDERS if table == "runtime_composite_part" else frozenset()
            if refs - listed - allowed:
                raise ValueError("Missing graphic in " + table + ": " + str(sorted(refs - listed - allowed)))
    print(f"Graphics manifest, PNG headers and resource references: {len(listed)} verified")

if __name__ == "__main__":
    audit(Path(__file__).resolve().parents[1] / "app/src/main/assets/content")
