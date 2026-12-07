#!/usr/bin/env python3
"""Build a lossless tile pyramid from an already rectified, reviewed map.
Requires Pillow. No POI mutations, warping, or approval decisions.
Usage: python tools/build_hd_tiles.py master.png metadata.json output_dir
"""
import argparse
import hashlib
import json
import math
import os
import shutil
import tempfile
from pathlib import Path
from PIL import Image

TILE = 512
MAX_SIDE = 4096

def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()

def validate(meta):
    if not isinstance(meta, dict) or type(meta.get("schemaVersion")) is not int or meta["schemaVersion"] != 1:
        raise ValueError("metadata schemaVersion must be 1")
    for key in ("nodeId", "mapId", "attribution", "sourceRevision", "calibrationRef"):
        if not isinstance(meta.get(key), str) or not meta[key].strip():
            raise ValueError("missing " + key)
    if meta.get("status") not in ("experimental", "approved"):
        raise ValueError("explicit review status required")
    b = meta.get("logicalBounds")
    if not isinstance(b, list) or len(b) != 4 or any(type(v) not in (int,float) or not math.isfinite(v) for v in b) or b[2] <= b[0] or b[3] <= b[1]:
        raise ValueError("invalid logicalBounds")
    return {k: meta[k] for k in ("schemaVersion","nodeId","mapId","attribution","sourceRevision","calibrationRef","status","logicalBounds")}

def build(master, metadata, destination):
    meta = validate(json.loads(metadata.read_text(encoding="utf-8")))
    if destination.exists():
        raise FileExistsError(destination)
    destination.parent.mkdir(parents=True, exist_ok=True)
    source_hash = digest(master)
    with Image.open(master) as source:
        if source.format != "PNG" or max(source.size) > MAX_SIDE or min(source.size) < 1:
            raise ValueError("expected rectified PNG, maximum side 4096")
        image = source.convert("RGBA")
    if digest(master) != source_hash:
        raise ValueError("source changed during read")
    w,h = image.size
    divisors = [1]
    while max(math.ceil(w/divisors[-1]),math.ceil(h/divisors[-1])) > TILE:
        divisors.append(divisors[-1]*2)
    temp = Path(tempfile.mkdtemp(prefix=".hd-",dir=destination.parent))
    try:
        levels = []
        for i,d in enumerate(reversed(divisors)):
            lw,lh = math.ceil(w/d),math.ceil(h/d)
            level = image if d == 1 else image.resize((lw,lh),Image.Resampling.LANCZOS)
            folder = temp / str(i)
            folder.mkdir()
            entries = []
            for y in range(math.ceil(lh/TILE)):
                for x in range(math.ceil(lw/TILE)):
                    tile = level.crop((x*TILE,y*TILE,min((x+1)*TILE,lw),min((y+1)*TILE,lh)))
                    path = folder / f"{x}_{y}.png"
                    tile.save(path,format="PNG")
                    entries.append(dict(x=x,y=y,width=tile.width,height=tile.height,path=path.relative_to(temp).as_posix(),sha256=digest(path)))
            levels.append(dict(width=lw,height=lh,scaleDivisor=d,tiles=entries))
        meta.update(rasterWidth=w,rasterHeight=h,tileSize=TILE,sourceSha256=source_hash,levels=levels)
        (temp/"manifest.json").write_text(json.dumps(meta,ensure_ascii=False,indent=2,allow_nan=False)+"\n",encoding="utf-8")
        if destination.exists():
            raise FileExistsError(destination)
        os.rename(temp,destination)
        print(f"{meta['mapId']}: {w}x{h}, {len(levels)} levels, {sum(len(l['tiles']) for l in levels)} tiles; {meta['status']}")
    finally:
        if temp.exists():
            shutil.rmtree(temp)

if __name__ == "__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for name in ("master","metadata","destination"):
        p.add_argument(name,type=Path)
    a=p.parse_args()
    build(a.master,a.metadata,a.destination)
