import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from PIL import Image
from build_hd_tiles import build
from validate_hd_tiles import validate_package

class ValidatorTests(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory(); self.addCleanup(tmp.cleanup)
        root=Path(tmp.name); self.out=root/'package'; self.manifest=self.out/'manifest.json'
        src=root/'master.png'; meta=root/'metadata.json'
        Image.new('RGBA',(513,517),(10,20,30,127)).save(src)
        meta.write_text(json.dumps(dict(schemaVersion=1,nodeId='n',mapId='m',attribution='a',sourceRevision='s',calibrationRef='c',status='experimental',logicalBounds=[0,0,513,517])))
        build(src,meta,self.out)
        self.m=json.loads(self.manifest.read_text())
    def save(self): self.manifest.write_text(json.dumps(self.m))
    def reject(self):
        with self.assertRaises((ValueError,OSError)): validate_package(self.out)
    def test_valid(self): self.assertEqual(validate_package(self.out),5)
    def test_approval(self):
        with self.assertRaises(ValueError): validate_package(self.out,True)
        self.m['status']='approved'; self.save(); self.assertEqual(validate_package(self.out,True),5)
    def test_schema(self): self.m['schemaVersion']=True; self.save(); self.reject()
    def test_bounds(self): self.m['logicalBounds']=[0,0,0,1]; self.save(); self.reject()
    def test_missing_tile(self): (self.out/'1/0_0.png').unlink(); self.reject()
    def test_checksum(self):
        p=self.out/'1/0_0.png'; p.write_bytes(p.read_bytes()+b'x'); self.reject()
    def test_duplicate_tile(self):
        self.m['levels'][1]['tiles'][1]=self.m['levels'][1]['tiles'][0]; self.save(); self.reject()
    def test_traversal(self): self.m['levels'][0]['tiles'][0]['path']='../master.png'; self.save(); self.reject()
    def test_wrong_lod(self): self.m['levels'][0]['scaleDivisor']=1; self.save(); self.reject()
    def test_extra_file(self): (self.out/'extra').write_text('x'); self.reject()
    def test_symlink(self):
        p=self.out/'1/0_0.png'; target=self.out.parent/'copy.png'; p.rename(target); p.symlink_to(target); self.reject()
    def test_wrong_dimensions_with_matching_hash(self):
        p=self.out/'1/0_0.png'; Image.new('RGBA',(1,1)).save(p); self.m['levels'][1]['tiles'][0]['sha256']=hashlib.sha256(p.read_bytes()).hexdigest(); self.save(); self.reject()
    def test_duplicate_json_key(self):
        self.manifest.write_text(self.manifest.read_text().replace('"schemaVersion": 1','"schemaVersion": 1, "schemaVersion": 1')); self.reject()
    def test_non_png_with_matching_hash(self):
        p=self.out/'1/0_0.png'; Image.new('RGB',(512,512)).save(p,format='JPEG'); self.m['levels'][1]['tiles'][0]['sha256']=hashlib.sha256(p.read_bytes()).hexdigest(); self.save(); self.reject()
if __name__=='__main__': unittest.main()
