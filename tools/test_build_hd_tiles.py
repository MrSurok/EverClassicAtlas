import unittest, tempfile, json, hashlib, math
from pathlib import Path
from PIL import Image, ImageChops
from build_hd_tiles import build, validate

META=dict(schemaVersion=1,nodeId='test-node',mapId='test-map',attribution='Тест',sourceRevision='test',calibrationRef='test',status='experimental',logicalBounds=[-20.5,10,1700,800])
class Tests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name); self.src=self.root/'source.png'; self.meta=self.root/'metadata.json'; self.out=self.root/'out'; self.meta.write_text(json.dumps(META))
    def check_size(self,w,h):
        im=Image.new('RGBA',(w,h),(12,34,56,0)); im.paste((200,100,50,127),(0,0,max(1,w//2),max(1,h//2))); im.putpixel((w-1,h-1),(1,2,3,255)); im.save(self.src)
        build(self.src,self.meta,self.out)
        m=json.loads((self.out/'manifest.json').read_text()); self.assertEqual(m['logicalBounds'],META['logicalBounds']); self.assertEqual(m['sourceSha256'],hashlib.sha256(self.src.read_bytes()).hexdigest()); self.assertEqual((m['rasterWidth'],m['rasterHeight']),(w,h)); self.assertEqual(m['status'],'experimental')
        for lev in m['levels']:
            d=lev['scaleDivisor']; lw,lh=math.ceil(w/d),math.ceil(h/d); self.assertEqual((lev['width'],lev['height']),(lw,lh)); joined=Image.new('RGBA',(lw,lh)); seen=set()
            for t in lev['tiles']:
                x,y=t['x'],t['y']; self.assertNotIn((x,y),seen); seen.add((x,y)); p=self.out/t['path']; self.assertEqual(t['sha256'],hashlib.sha256(p.read_bytes()).hexdigest()); tile=Image.open(p); self.assertEqual(tile.mode,'RGBA'); self.assertEqual(tile.size,(min(512,lw-x*512),min(512,lh-y*512))); self.assertEqual(tile.size,(t['width'],t['height'])); joined.paste(tile,(x*512,y*512))
            self.assertEqual(len(seen),math.ceil(lw/512)*math.ceil(lh/512)); expected=im if d==1 else im.resize((lw,lh),Image.Resampling.LANCZOS); self.assertEqual(joined.tobytes(),expected.tobytes())
    def test_odd_rectangle(self): self.check_size(1025,769)
    def test_maximum(self): self.check_size(4096,4096)
    def test_single_pixel(self): self.check_size(1,1)
    def test_thin(self): self.check_size(4096,1)
    def test_existing(self):
        self.out.mkdir(); marker=self.out/'keep'; marker.write_text('keep'); Image.new('RGBA',(1,1)).save(self.src)
        with self.assertRaises(FileExistsError): build(self.src,self.meta,self.out)
        self.assertEqual(marker.read_text(),'keep')
    def test_oversize(self):
        Image.new('RGBA',(4097,1)).save(self.src)
        with self.assertRaises(ValueError): build(self.src,self.meta,self.out)
        self.assertFalse(self.out.exists())
    def test_bad_format(self):
        Image.new('RGB',(10,10)).save(self.src,format='JPEG')
        with self.assertRaises(ValueError): build(self.src,self.meta,self.out)
    def test_bad_metadata(self):
        for changes in [dict(status='unknown'),dict(nodeId=' '),dict(logicalBounds=[0,0,0,1]),dict(logicalBounds=[0,0,float('nan'),1]),dict(schemaVersion=2)]:
            with self.subTest(changes=changes),self.assertRaises(ValueError): validate(META|changes)
    def test_schema_boolean(self):
        with self.assertRaises(ValueError): validate(META|{'schemaVersion':True})
    def test_schema_float(self):
        with self.assertRaises(ValueError): validate(META|{'schemaVersion':1.0})
if __name__=='__main__': unittest.main()
