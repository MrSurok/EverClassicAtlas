import hashlib
import json
import sqlite3
import struct
import tempfile
import unittest
from pathlib import Path
from audit_graphics import audit


class GraphicsAuditTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.path = 'graphics/' + 'a' * 64 + '.png'
        self.file = self.root / self.path
        self.file.parent.mkdir()
        self.data = b'\x89PNG\r\n\x1a\n\x00\x00\x00\x0dIHDR' + struct.pack('>II', 1, 1) + b'\0' * 9
        self.file.write_bytes(self.data)
        self.manifest = self.root / 'asset_manifest.json'
        self.rows = [dict(path=self.path, bytes=len(self.data), sha256=hashlib.sha256(self.data).hexdigest())]
        self.write_manifest()
        self.db = self.root / 'atlas_content.sqlite'
        with sqlite3.connect(self.db) as db:
            for table, col in [('runtime_resource','png_path'),('runtime_map_instance','png_path'),('runtime_composite_part','png_path'),('runtime_graphic_overlay','png_path'),('runtime_poi_sprite','sprite_png'),('runtime_overview','png_path'),('src_graphic','png_path'),('runtime_supplemental_graphic','png_path')]:
                db.execute(f'CREATE TABLE {table} ({col} TEXT)')
                db.execute(f'INSERT INTO {table} VALUES (?)', (self.path,))

    def write_manifest(self):
        self.manifest.write_text(json.dumps(self.rows), encoding='utf-8')

    def test_valid_read_only(self):
        before = self.db.read_bytes()
        audit(self.root)
        self.assertEqual(before, self.db.read_bytes())

    def test_hash_mismatch(self):
        self.file.write_bytes(self.data[:-1] + b'x')
        with self.assertRaisesRegex(ValueError, 'Manifest mismatch'):
            audit(self.root)

    def test_size_mismatch(self):
        self.rows[0]['bytes'] += 1
        self.write_manifest()
        with self.assertRaisesRegex(ValueError, 'Manifest mismatch'):
            audit(self.root)

    def test_duplicate(self):
        self.rows.append(self.rows[0])
        self.write_manifest()
        with self.assertRaisesRegex(ValueError, 'duplicate graphic'):
            audit(self.root)

    def test_unlisted_file(self):
        (self.file.parent / 'extra.png').write_bytes(self.data)
        with self.assertRaisesRegex(ValueError, 'inventory mismatch'):
            audit(self.root)

    def test_missing_file(self):
        self.file.unlink()
        with self.assertRaises(FileNotFoundError):
            audit(self.root)

    def test_missing_registry(self):
        with sqlite3.connect(self.db) as db:
            db.execute('DELETE FROM runtime_resource')
        with self.assertRaisesRegex(ValueError, 'registry mismatch'):
            audit(self.root)

    def test_dangling_sprite(self):
        with sqlite3.connect(self.db) as db:
            db.execute("UPDATE runtime_poi_sprite SET sprite_png='graphics/missing.png'")
        with self.assertRaisesRegex(ValueError, 'Missing graphic in runtime_poi_sprite'):
            audit(self.root)

    def test_invalid_header(self):
        data = b'x' * len(self.data)
        self.file.write_bytes(data)
        self.rows[0]['sha256'] = hashlib.sha256(data).hexdigest()
        self.write_manifest()
        with self.assertRaisesRegex(ValueError, 'Invalid PNG header'):
            audit(self.root)


if __name__ == '__main__':
    unittest.main()
