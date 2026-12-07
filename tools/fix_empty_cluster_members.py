#!/usr/bin/env python3
"""Conservative Stage17 POI correction. Run on a release candidate, before signing.
Default is a transactional dry run. Preserve raw UID, anchor and component schema.
"""
import argparse
import sqlite3
from pathlib import Path

TARGETS = (("o6092:0", 6092, "fprt_sewer02_"),
           ("o12306:0", 12306, "commonlands_sewer01"))
TITLE = "Неопознанная точка (UID 25216)"
DESCRIPTION = "В исходном кластере указан UID 25216 без названия, описания и индивидуальных координат. Положение кластера сохранено."


def fix(path, apply=False):
    with sqlite3.connect(Path(path).resolve().as_uri() + "?mode=rw", uri=True) as db:
        db.execute("PRAGMA foreign_keys=ON")
        db.execute("BEGIN IMMEDIATE")
        try:
            schema = db.execute("SELECT type,name,sql FROM sqlite_master ORDER BY type,name").fetchall()
            for poi_id, object_id, map_key in TARGETS:
                row = db.execute("""SELECT p.object_id,p.zone_key,p.uid,p.title,p.description,p.visibility,p.coordinate_status,o.tooltip,s.path
                    FROM poi p JOIN source_object o ON o.id=p.object_id JOIN src_source_file s ON s.id=o.source_id
                    WHERE p.id=?""", (poi_id,)).fetchone()
                if (row is None or row[:3] != (object_id,map_key,"25216") or
                    row[3:5] not in (("cluster_17844", ""), (TITLE, DESCRIPTION)) or
                    row[5:7] != ("anchor_only", "missing_member_coordinates") or
                    "UID: 25216 UID: 17844" not in row[7] or
                    row[8] != "EQ2MAP/eq2map/icons_"+map_key+".xml"):
                    raise ValueError("Unexpected source: " + poi_id)
                db.execute("UPDATE poi SET title=?,description=? WHERE id=?", (TITLE, DESCRIPTION, poi_id))
                for table in ("runtime_search_document", "runtime_search_fts"):
                    db.execute("DELETE FROM " + table + " WHERE kind='poi' AND doc_id=?", (poi_id,))
            if db.execute("PRAGMA integrity_check").fetchall() != [("ok",)] or db.execute("PRAGMA foreign_key_check").fetchall():
                raise ValueError("Integrity check failed")
            if schema != db.execute("SELECT type,name,sql FROM sqlite_master ORDER BY type,name").fetchall():
                raise ValueError("Schema changed")
            if apply:
                db.commit()
            else:
                db.rollback()
        except BaseException:
            db.rollback()
            raise
    print("2 verified cluster records; " + ("committed" if apply else "dry run rolled back"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database", type=Path)
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    fix(args.database, args.apply)
