#!/usr/bin/env python3
"""Read-only integrity gate for bundled Android content."""
import json
import sqlite3
from pathlib import Path
from collections import Counter
from hd_seed_inventory import replacement_paths, PLACEHOLDERS

root = Path(__file__).resolve().parents[1] / "app/src/main"
assets = root / "assets"
db = sqlite3.connect((assets / "content/atlas_content.sqlite").as_uri() + "?mode=ro", uri=True)
errors = []
replaced = replacement_paths(assets / "content")
def check(ok, message):
    if not ok:
        errors.append(message)
def rows(sql, args=()):
    return db.execute(sql, args).fetchall()

check(rows("PRAGMA quick_check") == [("ok",)], "SQLite quick_check")
check(not rows("PRAGMA foreign_key_check"), "SQLite foreign keys")
types = json.loads((assets / "icon_registry.json").read_text(encoding="utf-8"))["types"]
type_ids = {t["type_id"] for t in types}
check(len(type_ids) == len(types), "duplicate icon type ID")
resources = {p.stem for p in (root / "res").glob("drawable*/*") if p.is_file()}
for t in types:
    for size, name in t["android_drawable"].items():
        check(name in resources, f"missing drawable: {t['type_id']} {size} {name}")
for typ, count in rows("SELECT ui_type_id,count(*) FROM runtime_poi GROUP BY 1"):
    check(typ in type_ids, f"unknown POI icon type: {typ} ({count})")
check(not rows("SELECT p.id FROM runtime_poi p LEFT JOIN runtime_category c USING(category_key) WHERE c.category_key IS NULL"), "POI category missing")
for table, column in (("runtime_map_instance","png_path"),("runtime_poi_sprite","sprite_png")):
    for (path,) in rows(f"SELECT DISTINCT {column} FROM {table} WHERE {column} IS NOT NULL"):
        check((assets / "content" / path).is_file() or (table == "runtime_map_instance" and path in replaced), f"missing graphic: {table}: {path}")
ids = {r[0] for r in rows("SELECT id FROM runtime_poi")}
sprites = {r[0] for r in rows("SELECT id FROM runtime_poi_sprite")}
check(ids == sprites, "POI and sprite identities differ")
maps = set(rows("SELECT node_id,map_id FROM runtime_map_instance"))
links = json.loads((assets / "catalog/transition_registry.json").read_text(encoding="utf-8"))["links"]
for key, link in links.items():
    check(key in ids, f"missing transition source: {key}")
    check(link.get("source",{}).get("id") == key, f"source identity mismatch: {key}")
    for target in link["targets"]:
        check((target["node"],target["map"]) in maps, f"missing destination: {key}: {target['map']}")
        arrival = target.get("arrival")
        if arrival and arrival.get("id"):
            check(arrival["id"] in ids, f"missing arrival: {key}: {arrival['id']}")
floor_rows = rows("SELECT m.node_id,m.map_id,b.height_min,b.height_max,b.role FROM runtime_map_instance m JOIN geo_style_binding b ON b.style_id=m.geometry_style_id WHERE m.binding_kind='source_style' AND b.role IN ('height_layer','surface')")
for node,map_id,low,high,role in floor_rows:
    try:
        lo = float(low) if low not in (None,"") else float("-inf")
        hi = float(high) if high not in (None,"") else float("inf")
        check(lo < hi, f"invalid floor bounds: {node}/{map_id}")
    except (ValueError,TypeError):
        errors.append(f"invalid floor number: {node}/{map_id}")
for page,category in (("credits","miscellany"),("voice","socials"),("anim1","socials"),("anim2","socials"),("unanim","socials")):
    count = rows("SELECT count(*) FROM src_article_menu m JOIN src_source_file s ON s.id=m.source_id WHERE m.category=? AND m.node_path LIKE ? AND m.target_script IS NOT NULL",("infocenter/"+category,"%/Page[Task]%/Page["+page+"]/%/Button[%"))[0][0]
    check(count > 0, f"missing reference menu: {page}")
    print(f"Reference menu {page}: {count}")
print(f"POI: {len(ids)}; icon types: {len(types)}; maps: {len(maps)}")
print(f"Transitions: {len(links)} sources, {sum(len(v['targets']) for v in links.values())} directions")
print(f"Vertical candidates: {len(floor_rows)} maps")
for error in errors:
    print("ERROR:", error)
print(f"Errors: {len(errors)}")
db.close()
raise SystemExit(bool(errors))
