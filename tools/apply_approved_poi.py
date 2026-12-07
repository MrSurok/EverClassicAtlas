#!/usr/bin/env python3
"""Final runtime database generation step. Run on a copy after KoS migration, before hashing/signing."""
import argparse,sqlite3,json,pathlib,collections
p=argparse.ArgumentParser();p.add_argument('database');p.add_argument('--apply',action='store_true');p.add_argument('--assortment-output',type=pathlib.Path,help='Generate packaged merchant catalog after successful commit');a=p.parse_args();p.error('--assortment-output requires --apply') if a.assortment_output and not a.apply else None
rows=json.loads(pathlib.Path(__file__).with_name('approved_poi_decisions.json').read_text(encoding='utf8')); assert len(rows)==593 and len({r['id'] for r in rows})==593
merchants={r['id']:{'style':r['style_id'],'object':int(r['object_id']),'assortment':r['merchant_assortment'],'source':r['source_sha256']} for r in rows if r['merchant_assortment']}
assert len(merchants)==10 and collections.Counter(v['assortment'] for v in merchants.values())=={'alchemy':4,'jewelry':3,'mounts':3}
c=sqlite3.connect(a.database);c.execute('pragma foreign_keys=on');c.execute('begin immediate');counts=collections.Counter()
try:
 for key,ui,label in [('merchant','npc.merchant','Торговцы'),('service','service','Услуги'),('needs_clarification','unknown','Необходимо уточнение')]:
  old=c.execute('select type_id,label from runtime_category where category_key=?',(key,)).fetchone();assert old is None or old==(ui,label),(key,old)
  c.execute('insert or ignore into runtime_category values(?,?,?)',(key,ui,label))
 c.execute("update runtime_category set label='Внутризонное перемещение' where category_key='internal_movement' and label<>'Внутризонное перемещение'")
 for r in rows:
  id,k=r['id'],r['final_category']; found=c.execute('select p.object_id,p.style_id,pc.category_key,s.path,s.sha256 from poi p join poi_category pc on pc.poi_id=p.id join source_object o on o.id=p.object_id join src_source_file s on s.id=o.source_id where p.id=?',(id,)).fetchone()
  assert found and (found[0],found[1],found[3],found[4])==(int(r['object_id']),r['style_id'],r['source_path'],r['source_sha256']) and found[2] in (r['old_category'],k),(id,found)
  if k=='metadata_pending':
   for t in ('runtime_search_document','runtime_search_fts'):c.execute(f"delete from {t} where kind='poi' and doc_id=?",(id,))
  else:
   assert c.execute('select 1 from runtime_category where category_key=?',(k,)).fetchone()
   if found[2]!=k:c.execute('update poi_category set category_key=? where poi_id=?',(k,id))
  counts[k]+=1
 assert c.execute('pragma integrity_check').fetchone()==('ok',);assert not c.execute('pragma foreign_key_check').fetchall()
 print(json.dumps(dict(counts),ensure_ascii=False))
 if a.apply:c.commit()
 else:c.rollback()
except: c.rollback();raise
finally:c.close()

if a.assortment_output:
 a.assortment_output.parent.mkdir(parents=True,exist_ok=True)
 tmp=a.assortment_output.with_suffix(a.assortment_output.suffix+'.tmp')
 tmp.write_text(json.dumps(merchants,ensure_ascii=False,indent=2),encoding='utf8')
 tmp.replace(a.assortment_output)
