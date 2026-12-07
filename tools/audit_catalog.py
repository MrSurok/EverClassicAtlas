#!/usr/bin/env python3
"""Verify catalog identity and hierarchy without modifying application data."""
import json
from pathlib import Path
from collections import Counter

root = Path(__file__).resolve().parents[1] / "app/src/main/assets/catalog"
nodes = json.loads((root / "zone_index.json").read_text(encoding="utf-8"))["nodes"]
search = json.loads((root / "zone_search.json").read_text(encoding="utf-8"))
errors = []
by_id = {n["id"]: n for n in nodes}
for field in ("id", "mapStyle"):
    for value, count in Counter(n.get(field) for n in nodes if n.get(field)).items():
        if count > 1:
            errors.append(f"duplicate {field}: {value}")
for n in nodes:
    seen = {n["id"]}
    parent = n.get("parentId")
    depth = 0
    while parent:
        if parent in seen or parent not in by_id:
            errors.append(f"invalid hierarchy: {n['id']} -> {parent}")
            break
        seen.add(parent)
        depth += 1
        parent = by_id[parent].get("parentId")
    if depth != n.get("depth"):
        errors.append(f"incorrect depth: {n['id']}")
for item in search:
    n = by_id.get(item["id"])
    if n is None or n.get("parentId") != item.get("parentId"):
        errors.append(f"search hierarchy mismatch: {item['id']}")
for value, count in Counter(x["id"] for x in search).items():
    if count > 1:
        errors.append(f"duplicate search ID: {value}")
# Source-verified localized floor labels; assert both catalog and search agree.
expected = {
  "map:exp03_dun_crushbone_keep_0": "Крепость Костоломов (основной этаж)",
  "map:exp03_dun_crushbone_keep_1": "Крепость Костоломов (подвал)",
  "map:exp03_dun_crushbone_keep_2": "Крепость Костоломов (верхний этаж)",
  "map:exp03_dun_castle_mistmoore_1": "Замок Мистмура (верхний этаж)",
  "map:nektropos_castle_3": "Замок Нектропос. Уровень 4"
}
search_by_id = {n["id"]: n for n in search}
for ident, title in expected.items():
    if by_id[ident]["nameRu"] != title or by_id[ident]["searchName"] != title or search_by_id[ident]["name"] != title:
        errors.append("incorrect verified floor title: " + ident)
print(f"Catalog: {len(nodes)} nodes, {sum(bool(n.get('mapStyle')) for n in nodes)} styles, {len(search)} search entries")
for error in errors:
    print("ERROR:", error)
print(f"Errors: {len(errors)}")
raise SystemExit(bool(errors))
