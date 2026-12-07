#!/usr/bin/env python3
"""Check composite catalogue resolution against the actual bundled SQLite and PNGs."""
import argparse
import collections
import json
import sqlite3
from pathlib import Path
from hd_seed_inventory import replacement_paths, NODES, PLACEHOLDERS

EXPECTED = {"antonica":2,"commonlands":2,"enchanted":2,"feerrott":2,"rivervale":2,"varsoon":3,"wailingcaves":2}
OVERVIEWS = {"node:64":"antonica","node:78":"commonlands","node:131":"enchanted","node:144":"rivervale","node:161":"feerrott"}
def audit(root):
    root=Path(root)
    replaced=replacement_paths(root/"content")
    nodes=json.loads((root/"catalog/zone_index.json").read_text(encoding="utf-8"))["nodes"]
    db=sqlite3.connect((root/"content/atlas_content.sqlite").resolve().as_uri()+"?mode=ro",uri=True)
    try:
        parts=db.execute("SELECT p.node_id,p.style_id,p.png_path,p.width,p.height FROM runtime_composite_part p JOIN runtime_map_instance m ON m.node_id=p.node_id AND m.map_id=p.style_id AND m.role='seam_part'").fetchall()
        counts=collections.Counter(row[0] for row in parts)
        owners=collections.defaultdict(set)
        for style,node in db.execute("SELECT map_id,node_id FROM runtime_map_instance"): owners[style].add(node)
    finally:
        db.close()
    errors=[]
    for node,count in EXPECTED.items():
        if counts[node]!=count: errors.append(f"{node}: expected {count} parts, got {counts[node]}")
    by_style={}
    for node,style,path,w,h in parts:
        if owners[style]!={node}: errors.append(f"ambiguous style {style}"); continue
        by_style[style]=node
        if not path or not path.startswith("graphics/") or (not (root/"content"/path).is_file() and not (node in NODES and path in (replaced - PLACEHOLDERS))) or w<=0 or h<=0: errors.append(f"invalid graphic {style}")
    parents=collections.defaultdict(set)
    for n in nodes:
        if n.get("status")=="existing_style" and n.get("mapStyle") in by_style: parents[n["parentId"]].add(by_style[n["mapStyle"]])
    resolved={}
    for n in nodes:
        if n.get("status")=="planned" and n.get("name")=="Общая карта" and len(parents[n["parentId"]])==1:
            resolved[n["id"]]=next(iter(parents[n["parentId"]]))
    for id,node in OVERVIEWS.items():
        if resolved.get(id)!=node: errors.append(f"unresolved overview {id}: {node}")
    print("Composite parts:",dict(sorted(counts.items())))
    print("Resolved overview links:",resolved)
    for e in errors: print("ERROR:",e)
    print("Errors:",len(errors))
    return bool(errors)
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--assets",type=Path,default=Path(__file__).resolve().parents[1]/"app/src/main/assets")
    raise SystemExit(audit(p.parse_args().assets))
