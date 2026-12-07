#!/usr/bin/env python3
"""Validate the review overlay against the immutable Stage17 seed and optional original handoff."""
import argparse, csv, io, json, math, sqlite3, zipfile
from pathlib import Path
from PIL import Image
from build_hd_tiles import digest
from validate_hd_tiles import validate_package
from prepare_hd_review import SEED, HANDOFF, MAPS
from hd_seed_inventory import replacement_paths, NODES, POINTS, SEED as CURRENT_SEED

def require(ok,message):
    if not ok: raise ValueError(message)

def verify(root,db_path,handoff=None):
    require(digest(db_path)==CURRENT_SEED,'Incorrect current POI database')
    assets=root/'app/src/main/assets/content/hd_review'
    docs=root/'docs/hd-review-2026-12-03'
    reg=json.loads((docs/'work_register.json').read_text(encoding='utf-8'))
    require(reg['sqlite_sha256']==SEED and reg['source_archive_sha256']==HANDOFF and reg['approved']==0,'Wrong register revision/status')
    records={r['node']:r for r in reg['maps']}
    replacement_paths(root/"app/src/main/assets/content")
    require(set(records)==set(MAPS) and {p.name for p in assets.iterdir()}==NODES,'Wrong map set')
    if handoff: require(digest(handoff)==HANDOFF,'Wrong source archive')
    with sqlite3.connect(db_path.resolve().as_uri()+'?mode=ro',uri=True) as db:
        db.row_factory=sqlite3.Row;db.execute('PRAGMA query_only=ON')
        rows={r['id']:dict(r) for r in db.execute('SELECT * FROM runtime_poi WHERE coordinate_space=?',('composite_world_units',))}
        # Exact projection coordinates are pinned by review.json SHA-256 in replacement_paths.
        # Cross-check identities directly against the immutable SQLite, without regenerating projections.
        seen=set();tiles=0
        for node in sorted(NODES):
            folder=assets/node;record=records[node]
            require({p.name for p in folder.iterdir()}=={'tiles','review.json'},'Unexpected review resource')
            m=json.loads((folder/'tiles/manifest.json').read_text(encoding='utf-8'));rv=json.loads((folder/'review.json').read_text(encoding='utf-8'))
            n=validate_package(folder/'tiles');tiles+=n
            require(n==record['tiles'] and m['status']=='experimental' and m['mapId']=='@review' and m['sourceRevision']==SEED[:32] and m['nodeId']==node,'Invalid review manifest')
            w,h=m['rasterWidth'],m['rasterHeight'];require(m['logicalBounds']==[0,0,w,h] and [w,h]==[record['width'],record['height']],'Invalid review geometry')
            require(rv['schemaVersion']==1 and rv['nodeId']==node and rv['sourceRevision']==SEED[:32] and rv['sourceSha256']==m['sourceSha256']==record['source_sha256'],'Mismatched sidecar')
            require(len(rv['points'])==rv['pointCount']==POINTS[node],'Wrong point count')
            for p in rv['points']:
                require(p['id'] not in seen and p['id'] in rows,'Unknown/duplicate POI '+p['id']);seen.add(p['id']);r=rows[p['id']]
                require(r['node_id']==node and r['visibility'] in ('visible','anchor_only') and (r['uid'] or '')==p['uid'] and r['layer']==p['layer'] and (r['category_key'] or '')==p['category'] and (r['title'] or '')==p['title'] and (r['visibility']=='anchor_only')==p['uncertain'],'POI identity or visibility mismatch '+p['id'])
                require(math.isfinite(p['x']) and math.isfinite(p['y']) and 0<=p['x']<w and 0<=p['y']<h,'Invalid position '+p['id'])
            if handoff:
                with zipfile.ZipFile(handoff) as z:
                    source=z.read(MAPS[node][0])
                import hashlib
                require(hashlib.sha256(source).hexdigest()==record['source_sha256'],'Source checksum mismatch')
                with Image.open(io.BytesIO(source)) as im:
                    master=im.convert('RGBA')
                for t in m['levels'][-1]['tiles']:
                    x,y=t['x']*512,t['y']*512
                    with Image.open(folder/'tiles'/t['path']) as tile:
                        require(tile.tobytes()==master.crop((x,y,x+t['width'],y+t['height'])).tobytes(),'Full resolution tile is not lossless')
            print(node,n,'tiles;',len(rv['points']),'points; verified',flush=True)
        require(len(seen)==sum(POINTS.values()) and tiles==404,'Incomplete overlay')
        require(not any('REJECTED_DO_NOT_USE' in p.parts for p in root.rglob('*')),'Rejected source included')
    require(digest(db_path)==CURRENT_SEED,'SQLite changed')
    return tiles,len(seen)
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('root',type=Path);ap.add_argument('database',type=Path);ap.add_argument('--handoff',type=Path);a=ap.parse_args()
    print('Verified totals:',verify(a.root,a.database,a.handoff))
