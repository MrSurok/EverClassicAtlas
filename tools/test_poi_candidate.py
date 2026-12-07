#!/usr/bin/env python3
"""Exercise the guarded POI repair on a disposable copy, never on bundled content."""
import hashlib
import shutil
import sqlite3
import tempfile
from pathlib import Path
from fix_empty_cluster_members import fix, TARGETS, TITLE, DESCRIPTION


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def snapshot(path):
    with sqlite3.connect(path.resolve().as_uri() + '?mode=ro', uri=True) as db:
        schema = db.execute('SELECT type,name,sql FROM sqlite_master ORDER BY type,name').fetchall()
        rows = db.execute('SELECT * FROM poi ORDER BY id').fetchall()
        cols = [r[1] for r in db.execute('PRAGMA table_info(poi)')]
        search = db.execute('SELECT * FROM runtime_search_document ORDER BY kind,doc_id').fetchall()
        fts = db.execute('SELECT kind,doc_id,node_id,normalized_title,normalized_body FROM runtime_search_fts ORDER BY kind,doc_id').fetchall()
        return schema, cols, rows, search, fts


def check(base):
    before = digest(base)
    with tempfile.TemporaryDirectory() as work:
        candidate = Path(work) / 'candidate.sqlite'
        shutil.copyfile(base, candidate)
        original = snapshot(candidate)
        fix(candidate)
        assert digest(candidate) == before, 'Dry run changed database bytes'
        fix(candidate, True)
        expected = {p[0] for p in TARGETS}
        after = snapshot(candidate)
        assert original[:2] == after[:2], 'Schema changed'
        cols = original[1]
        id_col, title_col, desc_col = (cols.index(c) for c in ('id', 'title', 'description'))
        wanted = []
        for row in original[2]:
            row = list(row)
            if row[id_col] in expected:
                row[title_col], row[desc_col] = TITLE, DESCRIPTION
            wanted.append(tuple(row))
        assert wanted == after[2], 'Unexpected POI changes'
        with sqlite3.connect(candidate.resolve().as_uri() + '?mode=ro', uri=True) as db:
            sc = [r[1] for r in db.execute('PRAGMA table_info(runtime_search_document)')]
        kind, doc = sc.index('kind'), sc.index('doc_id')
        assert [r for r in original[3] if not (r[kind] == 'poi' and r[doc] in expected)] == after[3], 'Unexpected search document changes'
        assert [r for r in original[4] if not (r[0] == 'poi' and r[1] in expected)] == after[4], 'Unexpected FTS changes'
        fix(candidate, True)
        assert snapshot(candidate) == after, 'Repair not logically idempotent'
    assert digest(base) == before, 'Bundled database changed'
    print('POI candidate: dry-run rollback, exact changes, schema, search, idempotence, original SHA-256 verified')


if __name__ == '__main__':
    check(Path(__file__).resolve().parents[1] / 'app/src/main/assets/content/atlas_content.sqlite')
