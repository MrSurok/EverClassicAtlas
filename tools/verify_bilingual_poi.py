"""Read-only validation of the bundled bilingual content database."""
import hashlib, sqlite3, sys
from pathlib import Path
p=Path(sys.argv[1]).resolve()
assert p.stat().st_size==93544448
assert hashlib.sha256(p.read_bytes()).hexdigest()=="1489cc1c0a0486f247b09d05deeed6b8f7173e65b18fad92c5aa5b253622b00f", "Bundled database SHA256 mismatch"
with sqlite3.connect(p.as_uri()+"?mode=ro",uri=True) as db:
    assert db.execute("PRAGMA integrity_check").fetchall()==[("ok",)]
    assert not db.execute("PRAGMA foreign_key_check").fetchall()
    for table in ("poi","runtime_poi","runtime_poi_sprite","runtime_search_poi"):
        cols={r[1] for r in db.execute("PRAGMA table_info("+table+")")}
        assert {"name","local_name","tooltip","local_tooltip","uid_zone"}<=cols, table
    assert db.execute("SELECT count(*) FROM poi").fetchone()[0]==13683
    assert db.execute("SELECT count(*) FROM runtime_poi").fetchone()[0]==13469
    fields="kind,doc_id,node_id,normalized_title,normalized_body"
    for a,b in (("runtime_search_document","runtime_search_fts"),("runtime_search_fts","runtime_search_document")):
        assert not db.execute(f"SELECT {fields} FROM {a} EXCEPT SELECT {fields} FROM {b}").fetchone(),a
    assert db.execute("SELECT count(*) FROM runtime_search_document").fetchone()[0]==14379
    assert db.execute("SELECT count(*) FROM runtime_search_document WHERE kind='poi' AND (instr(normalized_title,'sonius')>0 OR instr(normalized_body,'sonius')>0)").fetchone()[0]>0
print("Bilingual SQLite: hash, integrity, fields, counts and search PASS")
