#!/usr/bin/env python3
"""Audit actual map catalog bindings and HD render POI selection; never mutate assets."""
import json, sqlite3
from pathlib import Path
from collections import defaultdict
from hd_seed_inventory import PLACEHOLDERS
root=Path("app/src/main/assets")
db=sqlite3.connect((root/"content/atlas_content.sqlite").resolve().as_uri()+"?mode=ro",uri=True)
db.row_factory=sqlite3.Row
nodes=json.loads((root/"catalog/zone_index.json").read_text())["nodes"]
titles={r["id"]:r["name"] for r in nodes}
maps=defaultdict(set)
for r in db.execute("SELECT map_id,node_id,png_path FROM runtime_map_instance"):
    if r["png_path"] not in PLACEHOLDERS: maps[r["map_id"]].add(r["node_id"])
composite={}
for r in db.execute("SELECT p.style_id,p.node_id FROM runtime_composite_part p JOIN runtime_map_instance m ON m.node_id=p.node_id AND m.map_id=p.style_id AND m.role='seam_part'"):
    if maps[r["style_id"]]=={r["node_id"]}: composite[r["style_id"]]=r["node_id"]
parents=defaultdict(set)
for r in nodes:
    if r["status"]=="existing_style" and r["mapStyle"] in composite: parents[r["parentId"]].add(composite[r["mapStyle"]])
unbound=[];bound=0
for r in nodes:
    if r["status"]=="container":continue
    style=r["mapStyle"]
    available=r["status"]=="existing_style" and len(maps[style])==1
    if r["status"]=="planned" and r["name"]=="Общая карта":
        available=len(parents[r["parentId"]])==1
    if available:bound+=1
    else:unbound.append((r["id"],titles.get(r["parentId"],""),r["name"],style,r["status"],sorted(maps[style]),sorted(parents[r["parentId"]])))
# Inspect raw imported evidence, independently of runtime registration.
# Do not assume a blank inspection preview is a real map.
tables={r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
for table in sorted(tables):
    if table.startswith(("src_","geo_")) and any(k in table for k in ("style","graphic","resource","source_file")):
        cols=[r[1] for r in db.execute(f'PRAGMA table_info("{table}")')]
        print("SOURCE SCHEMA",table,cols)
        for entry in unbound:
            style=entry[3]
            if not style:continue
            keys=[c for c in cols if c in ("style_id","map_id","name","resource","path","source_path","relative_path","zone_key")]
            if not keys:continue
            cond=" OR ".join(f'lower(CAST("{c}" AS TEXT)) LIKE ?' for c in keys)
            args=["%"+style.lower()+"%"]*len(keys)
            for hit in db.execute(f'SELECT * FROM "{table}" WHERE '+cond+" LIMIT 8",args):
                print("SOURCE EVIDENCE",entry[0],table,json.dumps({k:str(hit[k])[:400] for k in hit.keys()},ensure_ascii=False))
for entry in unbound:
    if entry[1]!="Проблемные карты":continue
    style=entry[3]
    if len(maps[style])==1:
        print("INSPECTION",entry[0],"DIRECT",sorted(maps[style]))
    elif style=="lavastorm_2" and len(maps["lavastorm_1"])==1:
        print("INSPECTION",entry[0],"SUBSTITUTE lavastorm_1")
    else:
        resource="EQ2MAP/images/maps/map_lavastorm_2.dds" if style=="lavastorm_2" else "EQ2MAP/images/maps/map_blank.dds"
        row=db.execute("SELECT png_path,width,height FROM src_graphic WHERE resource=? AND png_path IS NOT NULL ORDER BY id LIMIT 1",(resource,)).fetchone()
        print("INSPECTION",entry[0],"PLACEHOLDER" if row and style!="lavastorm_2" else "SOURCE_IMAGE" if row else "ABSENT",resource,dict(row) if row else None)
# Resolve source MapStyle IDs explicitly; the generic source scan does not search id.
for entry in unbound:
    style=entry[3]
    if not style:continue
    for candidate in sorted({style,style.removesuffix(".xml")}):
        for row in db.execute("SELECT * FROM src_map_style WHERE id=?",(candidate,)):
            print("EXACT STYLE",entry[0],candidate,json.dumps(dict(row),ensure_ascii=False))
        for row in db.execute("SELECT * FROM runtime_map_instance WHERE map_id=?",(candidate,)):
            print("EXACT RUNTIME",entry[0],candidate,json.dumps(dict(row),ensure_ascii=False))
        for row in db.execute("SELECT * FROM src_graphic WHERE lower(resource) LIKE ?",("%"+candidate.lower()+"%",)):
            print("EXACT GRAPHIC",entry[0],candidate,json.dumps(dict(row),ensure_ascii=False))
# Discover frame table structure before attempting joins; report all relevant schema.
for table in sorted(tables):
    if table.startswith("src_") and "frame" in table:
        cols=[r[1] for r in db.execute(f'PRAGMA table_info("{table}")')]
        print("FRAME SCHEMA",table,cols)
        print("FRAME FOREIGN KEYS",table,[tuple(r) for r in db.execute(f'PRAGMA foreign_key_list("{table}")')])
        keys=[c for c in cols if c in ("style_id","map_style_id","map_id","id","name","resource","attrs")]
        for entry in unbound:
            if not entry[3] or not keys:continue
            candidate=entry[3].removesuffix(".xml")
            cond=" OR ".join(f'lower(CAST("{c}" AS TEXT)) LIKE ?' for c in keys)
            for hit in db.execute(f'SELECT * FROM "{table}" WHERE '+cond+" LIMIT 20",["%"+candidate.lower()+"%"]*len(keys)):
                print("FRAME EVIDENCE",entry[0],table,json.dumps(dict(hit),ensure_ascii=False))
print("CATALOG BOUND",bound,"UNBOUND",len(unbound))
for row in unbound:print("UNBOUND",*row,sep=" | ")
for r in nodes:
    if r["parentId"]=="node:52":
        print("FAYDARK",r["id"],r["name"],sorted(maps[r["mapStyle"]]),"composite",composite.get(r["mapStyle"]))
outside={"antonica":{"o393:0"},"commonlands":{"o1258:1","o1258:2","o1296:0"},"enchanted":{"o1683:0","o1806:0"}}
errors=[]
for folder in sorted((root/"content/hd_review").iterdir()):
    node=folder.name
    points={p["id"]:p for p in json.loads((folder/"review.json").read_text())["points"]}
    rows=db.execute("""SELECT p.id,p.layer,p.visibility,p.display_x,p.display_y,p.anchor_x,p.anchor_y FROM runtime_poi_sprite p JOIN runtime_category c ON c.category_key=p.category_key LEFT JOIN runtime_poi r ON r.id=p.id WHERE p.node_id=? AND p.coordinate_space='composite_world_units' AND p.visibility IN ('visible','anchor_only') ORDER BY p.id""",(node,))
    seen=set()
    for r in rows:
        uncertain=r["visibility"]=="anchor_only"
        if any(r[k] is None for k in (("anchor_x","anchor_y") if uncertain else ("display_x","display_y"))):continue
        id=r["id"];seen.add(id);p=points.get(id)
        if p is None:
            if id not in outside.get(node,set()):errors.append((node,id,"missing projection"))
        elif p["layer"].lower()!=r["layer"].lower() or p["uncertain"]!=uncertain:errors.append((node,id,"metadata mismatch"))
    print("HD RUNTIME",node,"rows",len(seen),"projected",len(points),"unused",sorted(set(points)-seen))
for e in errors:print("HD ERROR",e)
assert not errors, "Runtime POI selection mismatch"

# Inventory placeholder resources before any physical APK exclusion.
# Keep the immutable seed intact; do not remove a referenced asset.
for graphic in db.execute("SELECT id,resource,png_path FROM src_graphic WHERE lower(resource) LIKE '%/map_nomap.dds' OR lower(resource) LIKE '%/map_blank.dds'"):
    path=graphic["png_path"]
    print("PLACEHOLDER RESOURCE",dict(graphic))
    if not path:continue
    for table in sorted(tables):
        if not table.startswith(("runtime_","src_","geo_")):continue
        cols=[r[1] for r in db.execute(f'PRAGMA table_info("{table}")')]
        for col in cols:
            if col not in ("png_path","sprite_png","graphic_id","resource"):continue
            val=graphic["id"] if col=="graphic_id" else graphic["resource"] if col=="resource" else path
            count=db.execute(f'SELECT count(*) FROM "{table}" WHERE "{col}"=?',(val,)).fetchone()[0]
            if count:print("PLACEHOLDER REFERENCE",table,col,count,path)

# Explicitly inspect both paths even if the generic registry scan misses an entry.
from hd_seed_inventory import PLACEHOLDERS
for path in sorted(PLACEHOLDERS):
    for table,column in (("runtime_map_instance","png_path"),("runtime_composite_part","png_path"),("runtime_graphic_overlay","png_path"),("runtime_overview","png_path"),("runtime_supplemental_graphic","png_path"),("runtime_poi_sprite","sprite_png")):
        for row in db.execute(f'SELECT * FROM "{table}" WHERE "{column}"=?',(path,)):
            print("PLACEHOLDER EXACT RUNTIME",table,json.dumps(dict(row),ensure_ascii=False))

# Vertical map evidence: preserve source height ranges and names for comparison.
from collections import Counter
vertical = list(db.execute("""SELECT m.node_id,m.map_id,m.node_title,m.png_path,b.height_min,b.height_max,b.role,b.style_id
 FROM runtime_map_instance m JOIN geo_style_binding b ON b.style_id=m.geometry_style_id
 WHERE m.binding_kind='source_style' AND b.role IN ('height_layer','surface')
 ORDER BY m.node_id,m.map_id"""))
counts=Counter(r["node_id"] for r in vertical)
for row in vertical:
    if counts[row["node_id"]]<2:continue
    print("VERTICAL FRAME",json.dumps(dict(row),ensure_ascii=False))
    for title in db.execute("SELECT title,source FROM geo_style_title WHERE style_id=?",(row["style_id"],)):
        print("VERTICAL TITLE",row["map_id"],json.dumps(dict(title),ensure_ascii=False))
    for frame in db.execute("SELECT resource,source_rect FROM src_map_frame WHERE style_id=?",(row["style_id"],)):
        print("VERTICAL RESOURCE",row["map_id"],json.dumps(dict(frame),ensure_ascii=False))
print("VERTICAL FAMILIES",dict(sorted((n,c) for n,c in counts.items() if c>1)))

# Spatial evidence for overlapping floors and gaps; no inferred geometry.
for node in ("befallen","blackburrow","nektropos_castle","solusekseye","lavastorm","qey_adv03_caves","exp03_dun_mistmoore_catacombs"):
    for row in db.execute("""SELECT m.map_id,m.geometry_style_id,b.zone_rect,b.available_rect,b.available_priority,b.height_min,b.height_max,b.role
      FROM runtime_map_instance m JOIN geo_style_binding b ON b.style_id=m.geometry_style_id
      WHERE m.node_id=? ORDER BY m.map_id""",(node,)):
        print("FLOOR SPATIAL",json.dumps(dict(row),ensure_ascii=False))
        for cal in db.execute("SELECT style_id,sx,sy,tx,ty,status FROM cal_calibration WHERE style_id=?",(row["geometry_style_id"],)):
            print("FLOOR CALIBRATION",json.dumps(dict(cal),ensure_ascii=False))
        for points in db.execute("""SELECT zone_key,count(*) AS points,min(world_y) AS min_y,max(world_y) AS max_y
            FROM runtime_poi_sprite WHERE node_id=? AND zone_key=? GROUP BY zone_key""",(node,row["map_id"])):
            print("FLOOR POI RANGE",json.dumps(dict(points),ensure_ascii=False))

# Compare the two basement source layers by actual point identity and position.
for row in db.execute("PRAGMA table_info(runtime_poi_sprite)"):
    print("BASEMENT POI COLUMN",tuple(row))
for row in db.execute("""SELECT id,zone_key,style_id,title,world_x,world_y,world_z,display_x,display_y,layer,visibility
 FROM runtime_poi_sprite WHERE node_id='nektropos_castle' AND zone_key IN ('nektropos_castle_4','nektropos_castle_5')
 ORDER BY zone_key,id"""):
    print("BASEMENT POI",json.dumps(dict(row),ensure_ascii=False))

# Stage19: validate exact runtime transition identity, without geometry changes.
from pathlib import Path
from collections import Counter
registry=json.loads((Path(__file__).resolve().parents[1]/"app/src/main/assets/catalog/transition_registry.json").read_text(encoding="utf-8"))["links"]
identity=("id","node_id","zone_key","style_id","uid","source_name","description","layer")
stats=Counter()
issues=[]
def check_identity(obj,node,map_id,source):
    if not obj or obj.get("node_id")!=node:return False
    composite=db.execute("SELECT 1 FROM runtime_composite_part WHERE node_id=? LIMIT 1",(node,)).fetchone() is not None
    if not composite and obj.get("zone_key")!=map_id:return False
    sql="SELECT id,node_id,zone_key,style_id,uid,source_name,description,layer FROM runtime_poi WHERE id=? AND visibility='visible' AND display_x IS NOT NULL AND display_y IS NOT NULL AND coordinate_space=?"
    if source:sql+=" AND category_key='transition' AND NOT EXISTS(SELECT 1 FROM geo_transition_policy g WHERE g.node_id=runtime_poi.node_id OR g.node_id=runtime_poi.style_id)"
    found=list(db.execute(sql,(obj.get("id"),"composite_world_units" if composite else "style_pixels")))
    return len(found)==1 and all(str(obj.get(k) or "")==str(found[0][k] if found[0][k] is not None else "") for k in identity)
for ident,entry in registry.items():
    source=entry["source"]
    ok=check_identity(source,source["node_id"],source["zone_key"],True)
    stats["source_ok" if ok else "source_rejected"]+=1
    if not ok:issues.append(("source_rejected",ident))
    for target in entry["targets"]:
        node,map_id=target["node"],target["map"]
        found=list(db.execute("SELECT png_path FROM runtime_map_instance WHERE node_id=? AND map_id=?",(node,map_id)))
        if len(found)!=1:issues.append(("target_identity",ident,node,map_id));stats["target_rejected"]+=1
        elif found[0]["png_path"] in PLACEHOLDERS:stats["target_placeholder"]+=1;issues.append(("target_placeholder",ident,node,map_id))
        else:stats["target_map"]+=1
        arr=target.get("arrival")
        if arr:
            valid=check_identity(arr,node,map_id,False)
            stats["arrival_ok" if valid else "arrival_rejected"]+=1
            if not valid:issues.append(("arrival_rejected",ident,node,map_id,arr.get("id")))
        else:stats["arrival_unspecified"]+=1
print("TRANSITION IDENTITY AUDIT",dict(stats))
for issue in issues:print("TRANSITION REVIEW",json.dumps(issue,ensure_ascii=False))
