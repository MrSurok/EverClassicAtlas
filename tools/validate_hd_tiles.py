#!/usr/bin/env python3
"""Validate a v1 HD tile package without modifying it. Requires Pillow."""
import argparse
import hashlib
import json
import math
import re
from pathlib import Path
from PIL import Image


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, expected):
    return type(value) is int and value == expected


def sha(value):
    return isinstance(value, str) and re.fullmatch(r'[0-9a-f]{64}', value) is not None


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, 'duplicate JSON key: ' + key)
        result[key] = value
    return result


def validate_package(root, approved_only=False):
    root = Path(root)
    manifest = root / 'manifest.json'
    require(root.is_dir() and not root.is_symlink() and manifest.is_file() and not manifest.is_symlink(), 'missing or unsafe manifest')
    m = json.loads(manifest.read_text(encoding='utf-8'), object_pairs_hook=unique_object)
    require(isinstance(m, dict) and integer(m.get('schemaVersion'), 1), 'invalid schemaVersion')
    for key in ('nodeId', 'mapId', 'attribution', 'sourceRevision', 'calibrationRef'):
        require(isinstance(m.get(key), str) and bool(m[key].strip()), 'invalid ' + key)
    require(m.get('status') in ('experimental', 'approved'), 'invalid status')
    require(not approved_only or m['status'] == 'approved', 'experimental package not allowed')
    b = m.get('logicalBounds')
    require(isinstance(b, list) and len(b) == 4 and all(type(v) in (int, float) and math.isfinite(v) for v in b) and b[0] < b[2] and b[1] < b[3], 'invalid logicalBounds')
    w, h = m.get('rasterWidth'), m.get('rasterHeight')
    require(all(type(v) is int and 1 <= v <= 4096 for v in (w,h)), 'invalid raster dimensions')
    require(integer(m.get('tileSize'), 512) and sha(m.get('sourceSha256')), 'invalid tileSize or source hash')
    ds = [1]
    while max(math.ceil(w/ds[-1]), math.ceil(h/ds[-1])) > 512:
        ds.append(ds[-1]*2)
    levels = m.get('levels')
    require(isinstance(levels, list) and len(levels) == len(ds), 'invalid level count')
    expected_files = {'manifest.json'}
    expected_dirs = set()
    count = 0
    for i, d in enumerate(reversed(ds)):
        lev = levels[i]
        lw, lh = math.ceil(w/d), math.ceil(h/d)
        require(isinstance(lev, dict) and all(integer(lev.get(k),v) for k,v in [('width',lw),('height',lh),('scaleDivisor',d)]), 'invalid LOD geometry')
        expected = {(x,y) for y in range(math.ceil(lh/512)) for x in range(math.ceil(lw/512))}
        tiles = lev.get('tiles')
        require(isinstance(tiles,list) and len(tiles)==len(expected), 'invalid tile count')
        folder = root / str(i)
        require(folder.is_dir() and not folder.is_symlink(), 'unsafe LOD directory')
        expected_dirs.add(str(i))
        for t in tiles:
            require(isinstance(t,dict), 'invalid tile entry')
            x,y = t.get('x'),t.get('y')
            require(type(x) is int and type(y) is int and (x,y) in expected, 'duplicate or invalid tile coordinate')
            expected.remove((x,y))
            rel = f'{i}/{x}_{y}.png'
            require(t.get('path') == rel, 'noncanonical tile path')
            tw,th = min(512,lw-x*512),min(512,lh-y*512)
            require(integer(t.get('width'),tw) and integer(t.get('height'),th), 'invalid tile dimensions')
            p = root / rel
            require(p.is_file() and not p.is_symlink(), 'missing or unsafe tile: '+rel)
            require(sha(t.get('sha256')) and hashlib.sha256(p.read_bytes()).hexdigest()==t['sha256'], 'tile checksum mismatch: '+rel)
            with Image.open(p) as im:
                require(im.format=='PNG' and im.mode=='RGBA' and im.size==(tw,th) and getattr(im,'n_frames',1)==1, 'invalid PNG: '+rel)
                im.verify()
            with Image.open(p) as im:
                im.load()
            expected_files.add(rel)
            count += 1
    for p in root.rglob('*'):
        rel=p.relative_to(root).as_posix()
        require(not p.is_symlink() and ((p.is_file() and rel in expected_files) or (p.is_dir() and rel in expected_dirs)), 'unexpected entry: '+rel)
    return count


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('package',type=Path)
    parser.add_argument('--approved-only',action='store_true')
    args=parser.parse_args()
    try:
        count=validate_package(args.package,args.approved_only)
    except (ValueError,OSError,OverflowError,Image.DecompressionBombError) as exc:
        parser.exit(1,f'Invalid HD package: {exc}\n')
    print(f'Valid HD package: {count} tiles')
