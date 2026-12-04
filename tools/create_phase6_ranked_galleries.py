"""Original authored D-S gallery variants. Regenerate decompressed NBT exactly.

Compression containers may differ: regression tests compare the complete
decompressed NBT to the deterministic authored bytes, not gzip metadata.
"""
import argparse
import gzip
from pathlib import Path
from create_phase6_mine_gallery import DATA_VERSION, i, string, named, comp, sequence

LAYOUTS = {
    "C": {"name": "mithril_crypt", "size": (19, 9, 19),
          "palette": ["stone_bricks","mossy_stone_bricks","polished_andesite","chiseled_stone_bricks","mossy_cobblestone","soul_lantern","smooth_stone"], "ribs": [3,12], "arch": 6},
    "B": {"name": "adamantite_vault", "size": (23, 11, 21),
          "palette": ["deepslate_tiles","cracked_deepslate_tiles","polished_deepslate","chiseled_deepslate","polished_basalt","sea_lantern","deepslate_bricks"], "ribs": [3,15], "arch": 8},
    "A": {"name": "orichalcum_den", "size": (27, 15, 25),
          "palette": ["tuff_bricks","cracked_stone_bricks","polished_tuff","basalt","dripstone_block","ochre_froglight","orange_terracotta"], "ribs": [3,11,19], "arch": 12},
    "S": {"name": "aetherium_vault", "size": (29, 13, 27),
          "palette": ["polished_blackstone_bricks","cracked_polished_blackstone_bricks","polished_blackstone","chiseled_polished_blackstone","red_nether_bricks","shroomlight","smooth_basalt"], "ribs": [3,14,21], "arch": 10}
}

def cells(rank):
    w, _, _ = LAYOUTS[rank]["size"]
    return [(x,y,z) for x in (2,w-3) for y in range(1,5) for z in range(4,8)]

def palette(rank):
    return ["minecraft:"+name for name in ["air","stone","tuff",*LAYOUTS[rank]["palette"]]]

def blocks(rank):
    spec=LAYOUTS[rank]
    w,h,d=spec["size"]
    ribs,arch=spec["ribs"],spec["arch"]
    mid=w//2
    columns=(4,w-5) if rank=="A" else (5,w-6)
    for y in range(h):
        for z in range(d):
            for x in range(w):
                n=0
                if y==0:
                    n=5 if abs(x-mid)<=2 or z==d//2 else (4 if (x+z)%7==0 else 3)
                elif y==h-1:
                    n=6 if abs(x-mid)<=1 else 3
                elif x in (0,w-1) or z in (0,d-1):
                    n=4 if (x*17+y*3+z*11)%11==0 else 3
                elif x in (2,w-3) and 1<=y<=4 and 4<=z<=7:
                    n=1 if (x+y+z)%3 else 2
                elif x in (1,w-2) and 1<=y<=5 and 3<=z<=8:
                    n=7
                elif x in columns and z in ribs and y<=arch:
                    n=6 if y in (1,arch) else 7
                elif z in ribs and y==arch and min(columns)<=x<=max(columns):
                    n=6
                elif z in ribs and y==arch-1 and x in (mid-1,mid,mid+1):
                    n=8
                elif rank=="C" and x in (2,3,w-4,w-3) and z in (10,11,15,16) and y==1:
                    n=9
                elif rank=="B" and x in (2,w-3) and 11<=z<=16 and y<=2:
                    n=8 if y==2 else 6
                elif rank=="A" and x in (2,w-3) and 10<=z<=d-4 and y<=1+(x+z)%4:
                    n=7
                elif rank=="S" and x in (2,w-3) and 10<=z<=d-4 and y<=2:
                    n=8 if z%3==0 and y==2 else 9
                elif x in (1,w-2) and z%4==1 and y==3:
                    n=8
                yield (x,y,z),n

def structure_bytes(rank):
    spec=LAYOUTS[rank]
    states=[comp(named(8,"Name",string(name))) for name in palette(rank)]
    entries=[comp(named(9,"pos",sequence(3,[i(v) for v in pos])),named(3,"state",i(state)))
             for pos,state in blocks(rank)]
    return named(10,"",comp(named(3,"DataVersion",i(DATA_VERSION)),
        named(9,"size",sequence(3,[i(v) for v in spec["size"]])),
        named(9,"palette",sequence(10,states)),named(9,"blocks",sequence(10,entries)),
        named(9,"entities",sequence(10,[]))))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output_directory",type=Path)
    args=parser.parse_args()
    args.output_directory.mkdir(parents=True,exist_ok=True)
    for rank,spec in LAYOUTS.items():
        path=args.output_directory/(spec["name"]+".nbt")
        path.write_bytes(gzip.compress(structure_bytes(rank),compresslevel=9,mtime=0))

if __name__=="__main__":
    main()
