import json,sqlite3,sys,hashlib
from pathlib import Path
root=Path(__file__).resolve().parents[1]
db=root/'app/src/main/assets/content/atlas_content.sqlite'
assert hashlib.sha256(db.read_bytes()).hexdigest()=='1489cc1c0a0486f247b09d05deeed6b8f7173e65b18fad92c5aa5b253622b00f'
links=json.loads((root/'app/src/main/assets/catalog/poi_quest_links.json').read_text())
c=sqlite3.connect(db)
pairs=set()
for article,ids in links.items():
    assert c.execute("select count(*) from runtime_article_display where id=? and category like 'infocenter/quests%'",(article,)).fetchone()[0]==1
    for poi in ids:
        assert c.execute("select count(*) from runtime_poi where id=? and visibility in ('visible','anchor_only')",(poi,)).fetchone()[0]==1
        assert (poi,article) not in pairs
        pairs.add((poi,article))
assert (len(pairs),len({p for p,a in pairs}),len(links))==(632,493,99)
print("PASS: quest link references (632, 493, 99)")
