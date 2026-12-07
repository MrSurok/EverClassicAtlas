#!/usr/bin/env python3
"""Build a separate experimental HD review overlay from the verified Dec 3 handoff. No SQLite writes."""
import argparse,csv,hashlib,io,json,math,sqlite3,tempfile,zipfile,shutil
from collections import Counter
from pathlib import Path
from PIL import Image
from build_hd_tiles import build,digest
from validate_hd_tiles import validate_package
SEED='821687341a5e6753d41f9723d0aef418440865d3198b28acb21188f47e4eb0c2'
HANDOFF='bec46632525efde3693482bc83eee6a203001c8e163a0427701666b02cba50ff'
MAPS={
 'antonica':('Atlas_AC_dense/antonica_dense_candidate.png',536,'Антоника','Художественная геометрия: P95 4,49 исходного пикселя; независимая проверка обязательна.'),
 'commonlands':('Atlas_AC_dense/commonlands_dense_candidate.png',461,'Свободные земли','Художественная геометрия: P95 3,47; проверить ориентиры и 18 отсутствующих ID.'),
 'enchanted':('enchanted_remaster/enchanted_HD_4096.png',358,'Зачарованные земли','Стык принят; локальные поправки сохранены, не применены к мировым XYZ.'),
 'feerrott':('feerrott_remaster/feerrott_HD_4096.png',275,'Фиррот','Исходная калибровка сохранена; P95 расхождения мировых проекций 12,15.'),
 'rivervale':('rivervale_remaster/rivervale_HD_4096.png',136,'Речной Дол','Согласовать масштаб частей, края и авторство; P95 расхождения 56,57.'),
 'varsoon':('varsoon_remaster/varsoon_HD_4096.png',74,'Руины Варсуна','Поправки мировых проекций рассчитаны, но не применены.'),
 'wailingcaves':('artistic_candidates/wailingcaves_preliminary_accepted.png',0,'Воющие пещеры','Предварительное изображение. Калибровки и проекции POI нет.')}
def sha(b): return hashlib.sha256(b).hexdigest()
def out(p,v):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(v,ensure_ascii=False,indent=2,allow_nan=False)+'\n',encoding='utf-8')
def js(z,p):return json.loads(z.read(p).decode('utf-8-sig'))
def num(v):
 if v in (None,''):return None
 n=float(v)
 if not math.isfinite(n):raise ValueError('Nonfinite coordinate')
 return n
def matrices(node,styles,cal,ac,hd,w,h):
 if node in ac:
  a=ac[node];assert a['hd_size']==[w,h];rw,rh=a['reference_size'];l=min(cal[s]['zone_l'] for s in styles);t=min(cal[s]['zone_t'] for s in styles);r=max(cal[s]['zone_r'] for s in styles);kx,ky=w/(r-l),rw/(r-l)*h/rh
  return {s:[[(cal[s]['zone_r']-cal[s]['zone_l'])/(cal[s]['crop_r']-cal[s]['crop_l'])*kx,0,(cal[s]['zone_l']-l)*kx],[0,(cal[s]['zone_b']-cal[s]['zone_t'])/(cal[s]['crop_b']-cal[s]['crop_t'])*ky,(cal[s]['zone_t']-t)*ky]] for s in styles}
 t=js(hd,node+'_transform.json');assert t['hd_size']==[w,h] and set(t['source_to_reference'])==set(styles);cw,ch=t['canvas']
 for s in styles:assert [cal[s][k] for k in ('zone_l','zone_t','zone_r','zone_b')]==t['zone_rect'][s],s
 return {s:[[v*w/cw for v in m[0]],[v*h/ch for v in m[1]]] for s,m in t['source_to_reference'].items()}
def prepare(handoff,database,output,cache=None):
 if not __debug__:raise RuntimeError('Run without Python -O: invariant checks are mandatory')
 if digest(database)!=SEED or digest(handoff)!=HANDOFF:raise ValueError('Unexpected handoff or SQLite revision')
 if output.exists():raise FileExistsError(output)
 output.parent.mkdir(parents=True,exist_ok=True)
 with zipfile.ZipFile(handoff) as z,sqlite3.connect(database.resolve().as_uri()+'?mode=ro',uri=True) as db,tempfile.TemporaryDirectory(prefix='hd-review-',dir=output.parent) as tmp:
  root=Path(tmp)/'overlay';assets=root/'app/src/main/assets/content/hd_review';docs=root/'docs/hd-review-2026-12-03';docs.mkdir(parents=True)
  manifest={r['path']:r for r in js(z,'MANIFEST_SHA256.json') if not r['path'].startswith('REJECTED_DO_NOT_USE/')}
  if len(set(z.namelist()))!=len(z.namelist()):raise ValueError('Duplicate archive entry')
  def checked(p):
   if p not in manifest or p.startswith('REJECTED_DO_NOT_USE/'):raise ValueError('Disallowed source '+p)
   b=z.read(p)
   if len(b)!=manifest[p]['bytes'] or sha(b)!=manifest[p]['sha256']:raise ValueError('Source integrity failed '+p)
   return b
  for p in ['README_HD_FULL.md','Atlas_Map_Remaster_Pipeline_v1.md']:(docs/p).write_bytes(checked(p))
  dirs=('Atlas_AC_HD_Review/','Atlas_AC_HD_Warp/','Atlas_AC_dense/','Atlas_AC_projection/','Atlas_HD_projection_review/','Atlas_Rivervale_Varsoon_Calibration/','enchanted_calibration_review/','feerrott_calibration_review/','enchanted_remaster/','feerrott_remaster/','rivervale_remaster/')
  for p in sorted(manifest):
   if p.startswith(dirs) and p.endswith(('.json','.csv','.md')):
    f=docs/'evidence'/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(checked(p))
  nested={}
  for name in ['Atlas_AC_Projection_Review','Atlas_HD_Projection_Review_2026-12-02','Atlas_Rivervale_Varsoon_Calibration']:
   nested[name]=zipfile.ZipFile(io.BytesIO(checked(name+'.zip')))
   for p in nested[name].namelist():
    if '/' not in p and p.endswith(('.json','.csv','.md')):
     f=docs/'evidence'/name/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(nested[name].read(p))
  aczip=nested['Atlas_AC_Projection_Review'];hdzip=nested['Atlas_HD_Projection_Review_2026-12-02'];ac=js(aczip,'audit.json')
  db.row_factory=sqlite3.Row;db.execute('PRAGMA query_only=ON');cal={r['style_id']:dict(r) for r in db.execute('SELECT * FROM cal_calibration')};register=[];reconcile=[];global_ids=set()
  for node,(master_path,expected,title,note) in MAPS.items():
   parts=list(db.execute('SELECT * FROM runtime_composite_part WHERE node_id=? ORDER BY style_id',(node,)));styles=[p['style_id'] for p in parts];assert len(styles)==(3 if node=='varsoon' else 2)
   current={r['id']:dict(r) for r in db.execute('SELECT * FROM runtime_poi WHERE node_id=? AND coordinate_space=?',(node,'composite_world_units'))}
   data=checked(master_path);master=Path(tmp)/(node+'.png');master.write_bytes(data)
   with Image.open(master) as im:w,h=im.size
   mat=matrices(node,styles,cal,ac,hdzip,w,h) if expected else {}
   rows=list(csv.DictReader(io.StringIO((aczip if node in ac else hdzip).read(node+'_projection.csv').decode('utf-8-sig')))) if expected else []
   assert len(rows)==expected and len({r['id'] for r in rows})==expected
   points=[];cnt=Counter();error_max=0.;seen=set()
   for r in rows:
    assert r['id'] not in global_ids and r['style'] in styles
    global_ids.add(r['id']);seen.add(r['id']);x,y=num(r['hd_x']),num(r['hd_y']);sx,sy=num(r['source_x']),num(r['source_y']);m=mat[r['style']];px=m[0][0]*sx+m[0][1]*sy+m[0][2];py=m[1][0]*sx+m[1][1]*sy+m[1][2];err=math.hypot(x-px,y-py);error_max=max(error_max,err);inside=0<=x<w and 0<=y<h
    assert err<=1e-6 and (r['inside']=='True')==inside,r['id']
    v=current.get(r['id']);status='missing_current'
    if v:
     assert (str(v['uid'] or ''),v['style_id'],v['layer'],str(v['object_id']))==(r['uid'],r['style'],r['layer'],r['object_id']),r['id']
     for k in ('world_x','world_y','world_z'):
      a,b=v[k],num(r[k]);assert (a is None and b is None) or (a is not None and b is not None and abs(a-b)<=1e-6),r['id']
     cnt['matched']+=1
     if not inside:status='outside'
     elif v['visibility'] not in ('visible','anchor_only'):status='hidden'
     else:
      status='review_point';points.append(dict(id=v['id'],uid=v['uid'] or '',title=v['title'] or '',layer=v['layer'],category=v['category_key'] or '',uncertain=v['visibility']=='anchor_only',x=x,y=y))
    cnt[status]+=1;reconcile.append(dict(node=node,id=r['id'],uid=r['uid'],style=r['style'],layer=r['layer'],status=status,hd_x=x,hd_y=y,world_x=r['world_x'],world_y=r['world_y'],world_z=r['world_z'],source_method=r['method'],current_visibility=v['visibility'] if v else '',current_x=v['display_x'] if v else '',current_y=v['display_y'] if v else ''))
   missing=set(current)-seen
   for key in sorted(missing):
    v=current[key];reconcile.append(dict(node=node,id=key,uid=v['uid'],style=v['style_id'],layer=v['layer'],status='no_hd_projection',current_visibility=v['visibility'],current_x=v['display_x'],current_y=v['display_y']))
   bounds=[min(p['origin_x'] for p in parts),min(p['origin_y'] for p in parts),max(p['origin_x']+p['width'] for p in parts),max(p['origin_y']+p['height'] for p in parts)]
   credit='EQ2MAP — авторы оригинальных карт; EverClassic Atlas — HD-обработка'+('; Anthony Phipps' if node in ('varsoon','rivervale') else '')
   meta=dict(schemaVersion=1,nodeId=node,mapId='@review',attribution=credit,sourceRevision=SEED[:32],calibrationRef='docs/hd-review-2026-12-03/'+node+'.json',status='experimental',logicalBounds=[0,0,w,h]);folder=assets/node;folder.mkdir(parents=True);mp=Path(tmp)/(node+'.json');out(mp,meta)
   cached=cache/node/'tiles' if cache else None
   if cached and (cached/'manifest.json').is_file():
    old=json.loads((cached/'manifest.json').read_text(encoding='utf-8'));assert all(old.get(k)==v for k,v in meta.items()) and old['sourceSha256']==sha(data),node
    shutil.copytree(cached,folder/'tiles')
   else:build(master,mp,folder/'tiles')
   tiles=validate_package(folder/'tiles');print(node,tiles,'validated',flush=True)
   out(folder/'review.json',dict(schemaVersion=1,nodeId=node,sourceRevision=SEED[:32],sourceSha256=sha(data),title=title,note=note,pointCount=len(points),points=points))
   record=dict(node=node,title=title,master=master_path,source_sha256=sha(data),width=w,height=h,source_rows=expected,matched=cnt['matched'],missing_current=cnt['missing_current'],outside=cnt['outside'],hidden=cnt['hidden'],review_points=len(points),current_without_projection=len(missing),current_total=len(current),matrix_max_error_hd_px=error_max,tiles=tiles,canonical_bounds=bounds,status='experimental',note=note)
   out(docs/(node+'.json'),dict(record=record,source_to_hd=mat,original_part_geometry=[dict(p) for p in parts]));register.append(record)
  assert (sum(r['source_rows'] for r in register),sum(r['matched'] for r in register),sum(r['review_points'] for r in register))==(1840,1820,1808)
  with (docs/'projection_reconciliation.csv').open('w',encoding='utf-8-sig',newline='') as f:
   cols=list(dict.fromkeys(k for r in reconcile for k in r));writer=csv.DictWriter(f,fieldnames=cols);writer.writeheader();writer.writerows(reconcile)
  out(docs/'work_register.json',dict(schemaVersion=1,source_archive_sha256=HANDOFF,sqlite_sha256=SEED,maps=register,approved=0));out(docs/'source_manifest.json',[manifest[p] for p in sorted(manifest)])
  assert digest(database)==SEED
  root.rename(output);return register
if __name__=='__main__':
 p=argparse.ArgumentParser(description=__doc__)
 for n in ('handoff','database','output'):p.add_argument(n,type=Path)
 p.add_argument('--cache',type=Path);a=p.parse_args();print(json.dumps(prepare(a.handoff,a.database,a.output,a.cache),ensure_ascii=False,indent=2))
