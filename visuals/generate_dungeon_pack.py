#!/usr/bin/env python3
"""Optional original 1.21.1 dungeon textures. No new blocks or world generation."""
import argparse
import hashlib
import json
import math
from pathlib import Path

from generate_city_packs import (
    SIZE, clamp, mix, noise, periodic_noise, shade, texture, metadata,
    json_bytes, write_zip, preview, ARCH, ROADS,
)

PACK_NAME = "HG-Dungeon-Environments.zip"
# One explicit texture per material. Existing block shapes and lighting remain native.
MATERIALS = {
    "cave": {
        "tuff": ("Rough cavern rock", (74, 83, 78), "rock"),
        "calcite": ("Pale mineral deposits", (184, 188, 184), "mineral"),
        "dripstone_block": ("Layered cave sediment", (113, 87, 69), "sediment"),
        "deepslate_tiles": ("Deep cavern paving", (49, 54, 64), "masonry"),
    },
    "ruins": {
        "stone_bricks": ("Ancient cut-stone masonry", (116, 118, 111), "masonry"),
        "cracked_stone_bricks": ("Fractured ancient masonry", (107, 110, 104), "cracked"),
        "mossy_stone_bricks": ("Overgrown ruin masonry", (105, 112, 93), "moss"),
        "chiseled_stone_bricks": ("Ancient carved seal", (129, 126, 116), "seal"),
    },
    "temple": {
        "prismarine_bricks": ("Teal temple masonry", (49, 108, 104), "masonry"),
        "dark_prismarine": ("Deep teal engraved stone", (36, 71, 75), "seal"),
        "chiseled_sandstone": ("Sun temple carving", (181, 152, 99), "seal"),
        "cut_sandstone": ("Warm temple paving", (186, 159, 117), "ashlar"),
    },
    "frost": {
        "packed_ice": ("Glacial frost stone", (115, 170, 200), "frost"),
        "blue_ice": ("Deep crystalline ice", (59, 114, 188), "frost"),
        "snow": ("Fine snow cover", (229, 238, 242), "rock"),
        "light_blue_terracotta": ("Frozen temple panel", (81, 119, 148), "ashlar"),
    },
    "demon": {
        "nether_bricks": ("Dark infernal masonry", (66, 37, 43), "masonry"),
        "red_nether_bricks": ("Crimson fortress stone", (111, 35, 39), "masonry"),
        "polished_blackstone_bricks": ("Black basalt castle walls", (43, 43, 53), "masonry"),
        "gilded_blackstone": ("Infernal gold-veined stone", (49, 44, 46), "gilded"),
    },
    "omega": {
        "obsidian": ("Dark dimensional stone", (29, 22, 42), "void"),
        "crying_obsidian": ("Fractured dimensional stone", (36, 23, 55), "rift"),
        "amethyst_block": ("Violet dimensional crystal", (118, 74, 167), "crystal"),
        "purple_terracotta": ("Omega etched panel", (70, 43, 93), "seal"),
    },
    "volcanic": {
        "smooth_basalt": ("Smooth volcanic basalt", (49, 43, 43), "volcanic_rock"),
        "blackstone": ("Fractured volcanic rock", (52, 43, 41), "volcanic_rock"),
        "red_terracotta": ("Red mineral bands", (116, 57, 43), "mineral_bands"),
        "orange_terracotta": ("Copper-red volcanic paving", (150, 89, 52), "ashlar"),
    },
    "forest": {
        "moss_block": ("Deep emerald moss", (67, 106, 61), "enchanted_moss"),
        "rooted_dirt": ("Ancient root-laced soil", (95, 76, 51), "roots"),
        "mud_bricks": ("Forest shrine masonry", (111, 105, 77), "moss"),
        "stripped_dark_oak_log": ("Dark wood grain", (82, 61, 46), "woodgrain"),
    },
    "celestial": {
        "end_stone_bricks": ("Ivory celestial masonry", (202, 203, 181), "masonry"),
        "purpur_block": ("Pearlescent astral stone", (158, 134, 184), "celestial_stone"),
        "gold_block": ("Brushed celestial gold", (192, 157, 75), "celestial_gold"),
        "chiseled_quartz_block": ("Ivory constellation relief", (222, 220, 212), "constellation"),
    },
    "corrupted": {
        "soul_soil": ("Ashen corrupted ground", (74, 65, 74), "corrupt_soil"),
        "soul_sand": ("Weathered soul sand", (108, 87, 78), "soul_grain"),
        "warped_wart_block": ("Teal spreading growth", (37, 89, 88), "corrupt_growth"),
        "nether_wart_block": ("Crimson spreading growth", (99, 36, 49), "corrupt_growth"),
    },
}
DISPLAY = {"cave":"Cavern", "ruins":"Ancient ruins", "temple":"Arcane temple",
           "frost":"Frost dungeon", "demon":"Demon castle", "omega":"Omega realm",
           "volcanic":"Volcanic realm", "forest":"Enchanted forest", "celestial":"Celestial temple", "corrupted":"Corrupted wilderness"}


def brick_edges(x, y, width=32, height=16):
    rx=(x+(width//2 if (y//height)%2 else 0))%width
    ry=y%height
    return min(rx,ry,width-1-rx,height-1-ry)


def pixel(x,y,base,kind):
    fine=(noise(x,y,201)-.5)*12
    coarse=(periodic_noise(x,y,203,16)-.5)*20
    edge=min(x,y,SIZE-1-x,SIZE-1-y)
    if kind=="rock":
        return shade(base,coarse+fine)
    if kind=="mineral":
        vein=5*math.sin((x+y)*math.pi/8+coarse*.11)
        return shade(base,coarse*.65+fine+vein)
    if kind=="sediment":
        layer=6*math.sin(y*math.pi/8+periodic_noise(x,y,211,16)*2)
        return shade(base,layer+coarse*.6+fine)
    if kind in {"masonry","cracked","moss","ashlar"}:
        seam=brick_edges(x,y,32,32 if kind=="ashlar" else 16)
        color=shade(base,coarse*.5+fine+(-28 if seam==0 else 7 if seam==1 else 0))
        if kind=="cracked":
            line=abs((x+6*math.sin(y*.18))%29-14.5)
            if line<.8 and 4<y<57:
                return shade(color[:3],-28)
        if kind=="moss":
            moss=periodic_noise(x,y,219,8)
            if moss>.58:
                return mix(color[:3],(62,100,56),min(.8,(moss-.58)*2.4))+(255,)
        return color
    if kind=="seal":
        # Decorative concentric diamond, never a puzzle clue or live warning.
        dx=abs(x-31.5)
        dy=abs(y-31.5)
        diamond=dx+dy
        rim=min(abs(diamond-23),abs(diamond-12))
        if edge<2:
            return shade(base,-24 if edge==0 else 8)
        if rim<1.2:
            return shade(base,25)
        if dx<1.5 and dy<9 or dy<1.5 and dx<9:
            return shade(base,17)
        return shade(base,coarse*.35+fine*.6)
    if kind=="frost":
        ridge=abs(math.sin((x-y)*math.pi/16+periodic_noise(x,y,223,16)*2))
        return shade(base,coarse*.4+fine*.6+12*ridge**10)
    if kind=="gilded":
        vein=abs(math.sin(x*math.pi/16+y*math.pi/32+periodic_noise(x,y,229,16)*2))
        if vein>.975 and periodic_noise(x,y,233,8)>.4:
            return shade((188,143,65),fine)
        return shade(base,coarse*.6+fine)
    if kind in {"void","rift"}:
        field=math.sin(x*math.pi/16+y*math.pi/32+periodic_noise(x,y,239,16)*2)
        if kind=="rift" and abs(field)>.986:
            return shade((151,65,196),fine)
        return shade(base,coarse*.6+fine+5*field)
    if kind=="crystal":
        facet=(int((x+y)/8)+int((x-y+64)/16))%4
        return shade(base,(facet-1.5)*10+fine*.7)
    if kind=="volcanic_rock":
        # Dark angular fracture planes, with restrained rusty mineral accents.
        seam=abs(math.sin((x+y)*math.pi/16+periodic_noise(x,y,241,16)*2))
        band=periodic_noise(x,y,243,8)
        color=shade(base,coarse*.9+fine)
        if seam>.986:
            return mix(color[:3],(108,62,42),.35+.25*band)+(255,)
        return color
    if kind=="mineral_bands":
        layer=math.sin(y*math.pi/8+periodic_noise(x,y,251,16)*2.5)
        return shade(base,coarse*.45+fine+7*layer)
    if kind=="enchanted_moss":
        field=periodic_noise(x,y,257,8)
        color=shade(base,coarse*.8+fine+12*(field-.5))
        if field>.72:
            return mix(color[:3],(111,152,81),.48)+(255,)
        return color
    if kind=="roots":
        root=abs(math.sin(x*math.pi/16+.8*math.sin(y*math.pi/16)+
                          periodic_noise(x,y,263,16)*1.5))
        color=shade(base,coarse*.6+fine)
        if root>.982:
            return mix(color[:3],(157,122,76),.55)+(255,)
        return color
    if kind=="woodgrain":
        grain=math.sin(x*math.pi/8+periodic_noise(x,y,269,16)*3)
        thin=math.sin(x*math.pi/2+periodic_noise(x,y,271,16)*2)
        return shade(base,7*grain+2*thin+fine*.45)
    if kind=="celestial_stone":
        vein=abs(math.sin((x-y)*math.pi/16+periodic_noise(x,y,277,16)*2))
        color=shade(base,coarse*.45+fine*.5)
        return mix(color[:3],(231,218,245),.48)+(255,) if vein>.982 else color
    if kind=="celestial_gold":
        if edge==0:
            return shade(base,-19)
        if edge==1:
            return shade(base,12)
        stripe=(noise(0,y,281)-.5)*9
        reflection=6*math.cos(2*math.pi*x/SIZE)
        return shade(base,stripe+reflection+fine*.4)
    if kind=="constellation":
        # Fixed decorative points and relief lines; not clues to puzzles.
        dx=abs(x-31.5);dy=abs(y-31.5)
        if edge==0:
            return shade(base,-23)
        if abs(dx+dy-22)<1.0 or (dx<.9 and dy<22) or (dy<.9 and dx<22):
            return shade(base,-31)
        if any((x-a)**2+(y-b)**2<5 for a,b in ((32,10),(10,32),(32,32),(53,32),(32,53))):
            return shade(base,-48)
        return shade(base,coarse*.23+fine*.35)
    if kind=="corrupt_soil":
        grain=periodic_noise(x,y,283,8)
        return shade(base,coarse*.9+fine+(grain-.5)*12)
    if kind=="soul_grain":
        # Distinct granular texture retains soul sand's existing recessed top.
        grain=noise(x//2,y//2,293)
        return shade(base,coarse*.6+fine+(grain-.5)*16)
    if kind=="corrupt_growth":
        cell=periodic_noise(x,y,307,8)
        ridge=abs(math.sin((x+y)*math.pi/8+periodic_noise(x,y,311,16)*2))
        return shade(base,coarse*.65+fine+(cell-.5)*20-9*ridge**12)
    raise ValueError("Unknown dungeon material: "+kind)


def catalog():
    files={"pack.mcmeta":metadata("HG Dungeon Environments","Optional ten-theme dungeon material library")}
    files["pack.png"]=texture(lambda x,y: (179,118,232,255) if
        abs(math.hypot((x-31.5)/.78,y-31.5)-23)<2 else
        (61,35,91,255) if math.hypot((x-31.5)/.78,y-31.5)<23 else (21,18,31,255))
    descriptions=[]
    for theme,materials in MATERIALS.items():
        for block,(label,color,kind) in materials.items():
            path="assets/minecraft/textures/block/"+block+".png"
            if path in files:
                raise ValueError("Duplicate dungeon material "+block)
            data=texture(lambda x,y:pixel(x,y,color,kind))
            files[path]=data
            descriptions.append((DISPLAY[theme],block,label,data))
    return files,descriptions


def check_catalog(files):
    blocks=[b for materials in MATERIALS.values() for b in materials]
    if len(blocks)!=len(set(blocks)) or len(blocks)!=40:
        raise ValueError("Invalid theme catalog")
    if set(blocks)&(set(ARCH)|set(ROADS)|{"black_concrete"}):
        raise ValueError("Dungeon and city block palettes overlap")
    expected={"pack.mcmeta","pack.png"}|{"assets/minecraft/textures/block/"+b+".png" for b in blocks}
    if set(files)!=expected:
        raise ValueError("Unexpected dungeon resource override")
    if json.loads(files["pack.mcmeta"])["pack"]["pack_format"]!=34:
        raise ValueError("Wrong Minecraft resource pack version")


def build(output):
    output=Path(output).resolve()
    output.mkdir(parents=True,exist_ok=True)
    files,descriptions=catalog()
    check_catalog(files)
    write_zip(output/PACK_NAME,files)
    gallery=preview(descriptions).decode().replace("City materials","Dungeon environments").replace(
        "City material library","Dungeon material library").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Ten independent material themes. Existing blocks and their behavior are unchanged.")
    (output/"dungeon-material-gallery.html").write_text(gallery,encoding="utf-8",newline="\n")
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
        "provenance":"Original procedural textures generated by visuals/generate_dungeon_pack.py.",
        "pack":{"filename":PACK_NAME,"sha256":hashlib.sha256((output/PACK_NAME).read_bytes()).hexdigest(),
                "entries":{p:hashlib.sha256(data).hexdigest() for p,data in sorted(files.items())}},
        "themes":{name:list(materials) for name,materials in MATERIALS.items()}}
    (output/"dungeon-pack-manifest.json").write_bytes(json_bytes(manifest))
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:
        files,_=catalog()
        check_catalog(files)
        print("Validated ten dungeon themes and 40 texture overrides.")
    else:
        print(json.dumps(build(args.output),indent=2))
