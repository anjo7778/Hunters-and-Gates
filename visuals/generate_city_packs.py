#!/usr/bin/env python3
"""Generate original, optional 1.21.1 city materials and road-marking packs.

No downloaded artwork, third-party assets, dependencies, world edits, or
generated city structures. The vanilla block ID choices are intentional.
"""
import argparse
import base64
import hashlib
import html
import json
import math
import struct
import zipfile
import zlib
from pathlib import Path

SIZE = 64
ARCH = {
    "gray_concrete": ("Graphite facade", (72, 77, 83), "panel"),
    "light_gray_concrete": ("Precast sidewalk", (167, 173, 176), "paving"),
    "white_concrete": ("White architectural concrete", (219, 222, 218), "concrete"),
    "brown_concrete": ("Warm sandstone-tone facade", (117, 91, 71), "panel"),
    "blue_concrete": ("Blue facade panel", (45, 76, 103), "panel"),
    "cyan_concrete": ("Teal commercial panel", (49, 107, 115), "panel"),
    "smooth_stone": ("Polished lobby tile", (159, 161, 156), "tile"),
    "glass": ("Clear window glass", (134, 172, 187), "glass"),
    "glass_pane_top": ("Window edge", (134, 172, 187), "glass_edge"),
    "polished_andesite": ("Graphite stone floor", (83, 88, 94), "stone"),
    "polished_diorite": ("Ivory terrazzo counter", (198, 196, 188), "terrazzo"),
    "iron_block": ("Brushed stainless steel", (161, 173, 181), "metal"),
    "quartz_block_side": ("White interior wall panel", (220, 221, 215), "panel"),
    "quartz_block_top": ("Acoustic ceiling tile", (215, 218, 214), "ceiling"),
    "quartz_block_bottom": ("Acoustic ceiling underside", (215, 218, 214), "ceiling"),
    "light_blue_concrete": ("Muted office blue", (116, 156, 179), "concrete"),
    "green_concrete": ("Muted commercial green", (70, 105, 83), "panel"),
    "light_gray_wool": ("Woven office carpet", (143, 149, 155), "carpet"),
    "sea_lantern": ("Modern recessed light panel", (218, 232, 231), "light"),
    "gray_stained_glass": ("Smoke-tinted office glass", (66, 83, 97), "tinted_glass"),
    "gray_stained_glass_pane_top": ("Smoke-tinted window edge", (66, 83, 97), "tinted_edge"),
}
ROADS = {
    "white_glazed_terracotta": ("White solid line", "white_line"),
    "yellow_glazed_terracotta": ("Yellow dashed line", "yellow_dash"),
    "light_gray_glazed_terracotta": ("Pedestrian crossing", "crosswalk"),
    "orange_glazed_terracotta": ("Parking corner", "parking_corner"),
}
ROAD_BASE = (49, 51, 54)
ARCH_NAME = "HG-City-Architecture.zip"
ROAD_NAME = "HG-City-Roads.zip"


def json_bytes(value):
    return (json.dumps(value, indent=2, ensure_ascii=True, sort_keys=True) + "\n").encode()


def clamp(value):
    return max(0, min(255, int(round(value))))


def mix(a, b, amount):
    return tuple(clamp(x + (y-x)*amount) for x, y in zip(a,b))


def noise(x, y, seed=0):
    # Stable integer hash; independent of the process's random/hash seed.
    n = (x*0x1F123BB5 + y*0x05491333 + seed*0x165667B1) & 0xFFFFFFFF
    n = ((n ^ (n >> 16))*0x45D9F3B) & 0xFFFFFFFF
    n = ((n ^ (n >> 16))*0x45D9F3B) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 65535)/65535


def periodic_noise(x,y,seed,cell):
    cells=SIZE//cell
    xx=x/cell
    yy=y/cell
    ix,iy=int(xx),int(yy)
    tx,ty=xx-ix,yy-iy
    tx=tx*tx*(3-2*tx)
    ty=ty*ty*(3-2*ty)
    a=noise(ix%cells,iy%cells,seed)
    b=noise((ix+1)%cells,iy%cells,seed)
    c=noise(ix%cells,(iy+1)%cells,seed)
    d=noise((ix+1)%cells,(iy+1)%cells,seed)
    return (a+(b-a)*tx)*(1-ty)+(c+(d-c)*tx)*ty


def shade(base, n):
    return tuple(clamp(v+n) for v in base)+(255,)


def asphalt(x,y):
    coarse=(periodic_noise(x,y,7,8)-.5)*10
    fine=(noise(x,y,17)-.5)*16
    grit=noise(x,y,29)
    return shade(ROAD_BASE,coarse+fine+(12 if grit>.965 else -7 if grit<.025 else 0))


def marked(x,y,kind):
    # Marks are laid out in UV space. The original directional blockstate
    # rotates the top model with its facing; no new blockstates are defined.
    under=asphalt(x,y)
    if kind=="white_line":
        inside=27<=x<37
        paint=(222,224,218)
    elif kind=="yellow_dash":
        inside=27<=x<37 and 12<=y<52
        paint=(230,191,64)
    elif kind=="crosswalk":
        inside=7<=x<57 and (8<=y<20 or 36<=y<48)
        paint=(224,226,220)
    elif kind=="parking_corner":
        inside=(27<=x<34 and y>=29) or (29<=y<36 and x>=27)
        paint=(220,162,75)
    else:
        raise ValueError("Unregistered road mark")
    if not inside:
        return under
    amount=.91+.08*noise(x,y,41)
    if noise(x,y,42)>.982:
        amount=.48  # sparse, bounded paint wear
    return mix(under[:3],paint,amount)+(255,)


def architecture(x,y,base,kind):
    if kind=="glass":
        # Binary alpha: no extra translucent faces, no fake reflections
        # over the whole window. Sparse diagonal marks are near the edge.
        edge=min(x,y,SIZE-1-x,SIZE-1-y)
        if edge<2:
            return (123,156,169,255)
        if edge==2:
            return (188,211,216,255)
        if (5<=x<=14 and 5<=y<=14 and x+y in (18,19)) or (
                49<=x<=58 and 49<=y<=58 and x+y in (106,107)):
            return (204,226,230,255)
        return (0,0,0,0)
    if kind=="glass_edge":
        # Vanilla pane-top uses the center strip of this texture.
        if abs(x-31.5)<5 or abs(y-31.5)<5:
            return (*base,255)
        return (0,0,0,0)
    if kind=="tinted_glass":
        # Actual translucent stained glass retains a sparse frame and a clear
        # smoke-tinted center. No connected-texture dependency.
        edge=min(x,y,SIZE-1-x,SIZE-1-y)
        if edge<2:
            return (*mix(base,(151,173,185),.36),220)
        if edge==2:
            return (*mix(base,(200,217,222),.62),148)
        return (*base,66)
    if kind=="tinted_edge":
        if abs(x-31.5)<5 or abs(y-31.5)<5:
            return (*base,180)
        return (0,0,0,0)
    variation=(periodic_noise(x,y,101,16)-.5)*9+(noise(x,y,103)-.5)*5
    if kind=="concrete":
        return shade(base,variation)
    edge=min(x,y,SIZE-1-x,SIZE-1-y)
    if kind=="panel":
        if edge==0:
            return shade(base,-20)
        if y==1 or x==1:
            return shade(base,10)
        if (x in (5,6,57,58)) and (y in (5,6,57,58)):
            return shade(base,-12)
        return shade(base,variation)
    if kind=="paving":
        # Two offset rows of large rectangular precast pavers.
        ry=y%32
        rx=(x+(32 if y>=32 else 0))%64
        if ry==0 or rx==0:
            return shade(base,-27)
        if ry==1 or rx==1:
            return shade(base,-8)
        if ry==31 or rx==63:
            return shade(base,8)
        return shade(base,variation)
    if kind=="stone":
        if edge==0:
            return shade(base,-22)
        if edge==1:
            return shade(base,7)
        # Low-contrast diagonal veining, with a periodic texture interior.
        veins=2.8*math.sin(2*math.pi*(x+y)/32+periodic_noise(x,y,113,16)*1.8)
        return shade(base,variation+veins)
    if kind=="terrazzo":
        if edge==0:
            return shade(base,-15)
        # Sparse multi-pixel mineral flecks with consistent tile boundaries.
        coarse=noise(x//2,y//2,107)
        grain=noise(x,y,109)
        fleck=-27 if coarse<.10 else 16 if coarse>.90 else 0
        return shade(base,variation+fleck+(grain-.5)*5)
    if kind=="metal":
        if edge<2:
            return shade(base,-16 if edge==0 else 11)
        brushing=(noise(0,y,151)-.5)*10+(noise(x,y,153)-.5)*3
        reflection=5*math.cos(2*math.pi*x/SIZE)
        return shade(base,brushing+reflection)
    if kind=="ceiling":
        grid=min(x%32,y%32,31-x%32,31-y%32)
        if grid==0:
            return shade(base,-27)
        if grid==1:
            return shade(base,8)
        perforation=-16 if x%5==2 and y%5==2 else 0
        return shade(base,variation*.5+perforation)
    if kind=="carpet":
        weave=(3 if (x+y)%2==0 else -3)+(3 if x%4==0 else 0)
        return shade(base,variation+weave)
    if kind=="light":
        # Keep the existing sea lantern's actual lighting behavior. Only its
        # image changes; this is not a new emissive or dynamic-light system.
        if edge<3:
            return shade((98,113,123),-3 if edge==0 else 3)
        if edge<5:
            return shade((183,194,199),0)
        diffuser=4*math.cos(2*math.pi*x/16)+2*math.cos(2*math.pi*y/16)
        return shade(base,variation*.45+diffuser)
    if kind=="tile":
        if edge==0:
            return shade(base,-24)
        if edge==1:
            return shade(base,8)
        return shade(base,variation*.48)
    raise ValueError("Unregistered architectural material")


def png(rows):
    height=len(rows)
    width=len(rows[0])
    if not width or any(len(row)!=width for row in rows):
        raise ValueError("Invalid image dimensions")
    raw=b"".join(b"\0"+bytes(c for pixel in row for c in pixel) for row in rows)
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data))
    # Use stored DEFLATE blocks for byte-identical assets across zlib versions.
    return (b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",width,height,8,6,0,0,0))
            +chunk(b"IDAT",zlib.compress(raw,0))+chunk(b"IEND",b""))


def texture(fn):
    return png([[fn(x,y) for x in range(SIZE)] for y in range(SIZE)])


def metadata(label,description):
    return json_bytes({"pack":{"pack_format":34,"description":label+" | "+description}})


def icon():
    def pixel(x,y):
        if y>48:
            return (42,46,54,255)
        for left,right,top in ((5,18,25),(21,39,9),(42,58,19)):
            if left<=x<=right and top<=y<=48:
                window=(x-left)%5 in (1,2) and (y-top)%7 in (2,3)
                return (113,188,220,255) if window else (71,91,116,255)
        return (21,29,46,255)
    return texture(pixel)


def catalog():
    arch={"pack.mcmeta":metadata("HG City Architecture","Optional vanilla material overrides"),
          "pack.png":icon()}
    road={"pack.mcmeta":metadata("HG City Roads","Optional concrete and directional road blocks"),
          "pack.png":icon()}
    descriptions=[]
    for block,(label,base,kind) in ARCH.items():
        path="assets/minecraft/textures/block/"+block+".png"
        data=texture(lambda x,y:architecture(x,y,base,kind))
        arch[path]=data
        descriptions.append(("Architecture",block,label,data))
    road["assets/minecraft/textures/block/black_concrete.png"]=texture(asphalt)
    descriptions.append(("Roads","black_concrete","Dark asphalt",road["assets/minecraft/textures/block/black_concrete.png"]))
    for block,(label,kind) in ROADS.items():
        path="assets/huntersgates_city/textures/block/"+kind+".png"
        data=texture(lambda x,y:marked(x,y,kind))
        road[path]=data
        # Preserve original facing blockstates and cubic silhouette. Change
        # only the referenced block model. Sides/bottom use the asphalt base.
        road["assets/minecraft/models/block/"+block+".json"]=json_bytes({
            "parent":"minecraft:block/cube_bottom_top",
            "textures":{"top":"huntersgates_city:block/"+kind,
                        "side":"minecraft:block/black_concrete",
                        "bottom":"minecraft:block/black_concrete"}
        })
        descriptions.append(("Roads",block,label,data))
    return arch,road,descriptions


def check_catalog(arch,road):
    expected_arch={"pack.mcmeta","pack.png"}|{"assets/minecraft/textures/block/"+block+".png" for block in ARCH}
    expected_road={"pack.mcmeta","pack.png","assets/minecraft/textures/block/black_concrete.png"}|{
        "assets/minecraft/models/block/"+b+".json" for b in ROADS}|{
        "assets/huntersgates_city/textures/block/"+kind+".png" for _,kind in ROADS.values()}
    if set(arch)!=expected_arch or set(road)!=expected_road:
        raise ValueError("Unexpected resource override")
    if (set(arch)&set(road))!={"pack.mcmeta","pack.png"}:
        raise ValueError("City pack resource collision")
    for files in (arch,road):
        if json.loads(files["pack.mcmeta"])["pack"]["pack_format"]!=34:
            raise ValueError("Wrong resource pack version")
        for path,data in files.items():
            if path.endswith(".png"):
                if data[:8]!=b"\x89PNG\r\n\x1a\n" or struct.unpack(">II",data[16:24])!=(SIZE,SIZE):
                    raise ValueError("Invalid city PNG: "+path)
            elif path.endswith(".json"):
                model=json.loads(data)
                if model.get("parent")!="minecraft:block/cube_bottom_top":
                    raise ValueError("Invalid road block model")
                for ref in model["textures"].values():
                    namespace,name=ref.split(":",1)
                    if "assets/"+namespace+"/textures/"+name+".png" not in road:
                        raise ValueError("Unresolved model texture: "+ref)


def write_zip(path,files):
    path.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(path,"w",compression=zipfile.ZIP_STORED) as archive:
        for name in sorted(files):
            info=zipfile.ZipInfo(name,date_time=(1980,1,1,0,0,0))
            info.create_system=3
            info.external_attr=0o100644<<16
            archive.writestr(info,files[name])
    with zipfile.ZipFile(path) as archive:
        if archive.testzip() is not None or archive.namelist()!=sorted(files):
            raise ValueError("Invalid city archive")
        for name in files:
            if archive.read(name)!=files[name]:
                raise ValueError("Pack resource changed while building")


def preview(descriptions):
    cards=[]
    for section,block,label,data in descriptions:
        url="data:image/png;base64,"+base64.b64encode(data).decode("ascii")
        cards.append('<article><div class="swatch" style="background-image:url('+url+')"></div>'
                     +'<strong>'+html.escape(label)+'</strong><small>'+html.escape(section)+' · material: '
                     +html.escape(block)+'</small></article>')
    return ("""<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<title>Hunters &amp; Gates — City materials</title><style>
*{box-sizing:border-box}body{background:#101720;color:#ecf2f7;font:15px system-ui,sans-serif;margin:32px auto;max-width:1060px;padding:0 20px}
h1{font-size:28px;margin:0 0 6px}p{color:#adbdca;line-height:1.5}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:16px}
article{border:1px solid #334556;background:#19232f;padding:12px;border-radius:8px;overflow-wrap:anywhere}
.swatch{height:148px;background-color:#314050;background-size:74px 74px;image-rendering:pixelated;border:1px solid #526471;margin-bottom:12px}
strong,small{display:block}small{color:#9caec0;margin-top:6px}</style><body><h1>City material library</h1>
<p>Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.
Road marks are top-face textures; the underlying blocks and their behavior are unchanged.</p><main>"""
            +"".join(cards)+"</main></body></html>\n").encode()


def build(output):
    output=Path(output).resolve()
    arch,road,descriptions=catalog()
    check_catalog(arch,road)
    output.mkdir(parents=True,exist_ok=True)
    write_zip(output/ARCH_NAME,arch)
    write_zip(output/ROAD_NAME,road)
    (output/"city-material-gallery.html").write_bytes(preview(descriptions))
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
              "provenance":"Original procedural textures generated by visuals/generate_city_packs.py; no third-party art.",
              "packs":{}}
    for name,files in ((ARCH_NAME,arch),(ROAD_NAME,road)):
        manifest["packs"][name]={
            "sha256":hashlib.sha256((output/name).read_bytes()).hexdigest(),
            "entries":{path:hashlib.sha256(data).hexdigest() for path,data in sorted(files.items())}}
    (output/"city-pack-manifest.json").write_bytes(json_bytes(manifest))
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:
        arch,road,_=catalog()
        check_catalog(arch,road)
        print(f"Validated {len(arch)+len(road)} original city-pack entries.")
    else:
        manifest=build(args.output)
        print(json.dumps(manifest,indent=2))
