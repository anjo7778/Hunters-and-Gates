#!/usr/bin/env python3
"""Original optional equipment pilot for the actual vanilla 1.21.1 gear UVs.

No donor artwork, models, gameplay metadata, shaders, or client mixins.
This is deliberately outside the reviewed nine-pack delivery bundle.
"""
import argparse
import hashlib
import json
from pathlib import Path

from generate_city_packs import png, noise, clamp, metadata, json_bytes, write_zip, preview

PACK = "HG-Equipment-Pilot.zip"
MATERIALS = {
    "iron": ((132, 151, 169), (220, 234, 244), (111, 157, 195), (37, 48, 65)),
    "diamond": ((44, 151, 145), (174, 244, 222), (100, 234, 219), (19, 52, 64)),
    "netherite": ((54, 51, 64), (139, 133, 153), (222, 66, 76), (20, 18, 30)),
}
PIECES = ("sword", "helmet", "chestplate", "leggings", "boots")
TRANSPARENT = (0, 0, 0, 0)


def rgba(rgb, offset=0):
    return tuple(clamp(c + offset) for c in rgb) + (255,)


def metal(palette, x, y, width, height, variant=0):
    base, light, accent, dark = palette
    edge = min(x, y, width-x, height-y)
    grain = (noise(int(x*2), int(y*2), 517+variant)-.5)*9
    if edge < .5:
        return rgba(dark, grain)
    if x < 1.1 or y < 1.0:
        return rgba(light, -15+grain)
    if width-x < 1.0 or height-y < 1.0:
        return rgba(base, -23+grain)
    ridge = abs(x-width*.5)
    delta = (5 if x<width*.5 else -7)+grain
    if ridge < .45 and 1.5<y<height-1.5:
        delta += 12
    return rgba(base, delta)


def sword_pixel(palette, x, y):
    # Longitudinal/cross-blade coordinates: lower-left grip, upper-right tip.
    # An original cutout silhouette with a continuous blade, crossguard,
    # wrapped grip, dark fuller and restrained engraved accents.
    base, light, accent, dark = palette
    s=(x-y+64)/2
    d=(x+y-64)/2
    a=abs(d)
    if 23<=s<59:
        width=4.5 if s<50 else 4.5*(59-s)/9
        if a>=width:
            return TRANSPARENT
        if width-a<.65:
            return rgba(dark)
        if d<0 and width-a<1.65:
            return rgba(light)
        if a<.65 and 26<s<49:
            return rgba(accent if int(s)%8 in (0,1,2) else dark)
        if 27<s<30 and a<2.4:
            return rgba(accent)
        return rgba(base,(13 if d<0 else -10)+(noise(x,y,891)-.5)*12)
    if 18<=s<24 and a<10.5-abs(s-20.5)*1.25:
        if a>7.7 or s<19 or s>22.8:
            return rgba(dark)
        if a<1.8 or 5.5<a<7:
            return rgba(accent)
        return rgba(light,-22)
    if 8<=s<19 and a<2.7:
        return rgba(dark,12 if int(s)%3==0 else -2)
    if 4<=s<9 and a<3.7-abs(s-6.5)*.6:
        return rgba(accent if 5.3<s<7.7 and a<1.2 else light,-20)
    return TRANSPARENT


def icon_pixel(palette, piece, x, y):
    # Separate authored inventory silhouettes, consistent with the worn sets.
    u=x+.5;v=y+.5
    a=abs(u-32)
    base, light, accent, dark = palette
    if piece=="helmet":
        inside=(12<=v<50 and a<22) and not (26<=v<50 and a<13)
        if not inside:return TRANSPARENT
        if 17<=v<20 and a<19:return rgba(accent)
        if 21<=v<25 and a<2:return rgba(light)
        return metal(palette,u-10,v-12,44,38)
    if piece=="chestplate":
        inside=(11<=v<28 and a<27) or (25<=v<54 and a<17)
        if not inside or (v<19 and a<7):return TRANSPARENT
        if 29<v<42 and abs(a-(v-29)*.55)<1.2:return rgba(accent)
        if 47<v<50 and a<16:return rgba(dark)
        return metal(palette,u-5,v-11,54,43)
    if piece=="leggings":
        inside=11<=v<54 and a<19 and (v<26 or a>2)
        if not inside:return TRANSPARENT
        if 14<v<17:return rgba(accent)
        if 31<v<34 or 48<v<51:return rgba(dark)
        return metal(palette,u-13,v-11,38,43)
    if piece=="boots":
        inside=18<=v<53 and 3<a<(17 if v<42 else 25)
        if not inside:return TRANSPARENT
        if 22<v<25:return rgba(accent)
        if 48<v<51:return rgba(dark)
        return metal(palette,u-7,v-18,50,35)
    raise ValueError("Unregistered equipment icon")


# Native 64x32 humanoid UV coordinates, doubled to 128x64.
# Each face is independent; unused UVs and facial openings stay transparent.
def faces(u,v,w,h,d,kind):
    return [(u+d,v,w,d,kind,"top"),(u+d+w,v,w,d,kind,"bottom"),
            (u,v+d,d,h,kind,"side"),(u+d,v+d,w,h,kind,"front"),
            (u+d+w,v+d,d,h,kind,"side"),(u+2*d+w,v+d,w,h,kind,"back")]


def regions(layer):
    if layer==1:
        return (faces(0,0,8,8,8,"helmet")+faces(16,16,8,12,4,"chest")
                +faces(40,16,4,12,4,"shoulder")+faces(0,16,4,12,4,"boot"))
    if layer==2:
        return faces(16,16,8,12,4,"waist")+faces(0,16,4,12,4,"leg")
    raise ValueError("Unknown armor layer")


def armor_pixel(palette, layer, px, py):
    u=(px+.5)/2;v=(py+.5)/2
    base, light, accent, dark=palette
    for x,y,w,h,part,face in regions(layer):
        if not (x<=u<x+w and y<=v<y+h):
            continue
        lx=u-x;ly=v-y
        side=face in ("front","back","side")
        if part=="helmet":
            if face=="bottom":return TRANSPARENT
            if face=="front" and 1.0<lx<w-1.0 and ly>=2.5:
                return TRANSPARENT
            if side and 1.0<ly<1.6:return rgba(accent)
        if part=="shoulder":
            if face=="bottom" or (side and ly>=7):return TRANSPARENT
            if side and 4.8<ly<5.5:return rgba(accent)
        if part=="boot":
            if face=="top" or (side and ly<7):return TRANSPARENT
            if side and 8.0<ly<8.7:return rgba(accent)
        if part=="waist":
            if face=="bottom" or (side and ly>=5):return TRANSPARENT
            if side and 2.0<ly<2.8:return rgba(accent)
        if part=="chest" and face=="front":
            # Engraved chevron and inset crest; only ordinary lit texture.
            if 2<ly<7.4 and abs(abs(lx-w/2)-(ly-2)*.52)<.48:
                return rgba(accent)
            if 8.6<ly<9.4:return rgba(dark)
        if part=="leg" and side:
            if 4.8<ly<5.4 or 9.2<ly<9.8:return rgba(dark)
            if face=="front" and 2<ly<4 and abs(lx-w/2)<.5:return rgba(accent)
        return metal(palette,lx,ly,w,h,layer)
    return TRANSPARENT


def item_path(material,piece):
    return "assets/minecraft/textures/item/"+material+"_"+piece+".png"


def layer_path(material,layer):
    return "assets/minecraft/textures/models/armor/"+material+"_layer_"+str(layer)+".png"


def expected_paths():
    return {item_path(m,p) for m in MATERIALS for p in PIECES}|{
        layer_path(m,l) for m in MATERIALS for l in (1,2)}


def catalog():
    files={}
    gallery=[]
    for name,palette in MATERIALS.items():
        for piece in PIECES:
            data=png([[(sword_pixel(palette,x,y) if piece=="sword" else icon_pixel(palette,piece,x,y))
                       for x in range(64)] for y in range(64)])
            files[item_path(name,piece)]=data
            gallery.append((name.title(),piece,name.title()+" "+piece,data))
        for layer in (1,2):
            data=png([[armor_pixel(palette,layer,x,y) for x in range(128)] for y in range(64)])
            files[layer_path(name,layer)]=data
            gallery.append((name.title(),"worn UV "+str(layer),name.title()+" worn armor layer "+str(layer),data))
    if set(files)!=expected_paths() or len(files)!=21:
        raise ValueError("Equipment pilot resource scope changed")
    files["pack.mcmeta"]=metadata("HG Equipment Pilot","Experimental vanilla iron, diamond and netherite gear art")
    files["pack.png"]=files[item_path("netherite","sword")]
    return files,gallery


def build(output):
    output=Path(output)
    output.mkdir(parents=True,exist_ok=True)
    files,gallery=catalog()
    write_zip(output/PACK,files)
    digest=lambda b:hashlib.sha256(b).hexdigest()
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,"optional":True,
              "default_enabled":False,"scope":"experimental; not part of managed bundle",
              "provenance":"Original generated cutout sprites and humanoid UV artwork; no donor pixels.",
              "pack":{"filename":PACK,"sha256":digest((output/PACK).read_bytes())},
              "resources":{p:{"sha256":digest(files[p]),"size":len(files[p])}
                           for p in sorted(expected_paths())}}
    (output/"equipment-pilot-manifest.json").write_bytes(json_bytes(manifest))
    html=preview(gallery).decode().replace("City materials","Equipment pilot").replace(
        "City material library","Equipment pilot — original artwork").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Original 64px item sprites and 128x64 worn UV sheets. These are texture previews, not in-game screenshots.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Optional ordinary-lit material colors and etched accents only; no elemental effects or gameplay changes.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"equipment-pilot-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    print(json.dumps(build(args.output),indent=2))
