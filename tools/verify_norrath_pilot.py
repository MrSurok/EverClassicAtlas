"""Check exact pilot artwork bytes; do not activate any link."""
import hashlib,json, pathlib, sys
from PIL import Image
root=pathlib.Path("app/src/main/assets")
j=json.loads((root/"norrath/map_hierarchy.json").read_text())
assert not j["enabled"] and not any(e["enabled"] for e in j["links"])
maps={m["id"]:m for m in j["maps"]}
for key in ("norrath_world","qeynos_region"):
    m=maps[key];p=root/m["asset_path"]
    assert p.is_file(), f"Missing pilot asset: {p}"
    assert hashlib.sha256(p.read_bytes()).hexdigest()==m["asset_sha256"], key
    with Image.open(p) as im:
        assert list(im.size)==m["image_size_px"],key
        im.verify()
    print(key,"PASS")
assert maps["game:antonica:antonica_0"]["map_id"]=="antonica_0"
print("Pilot assets verified; links remain disabled")
