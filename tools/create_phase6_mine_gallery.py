"""Deterministically author the original native ore-gallery structure (no donor assets)."""
import struct
import zlib
from pathlib import Path

SIZE = (15, 7, 13)
DATA_VERSION = 3955
PALETTE = [
    'minecraft:air', 'minecraft:stone_bricks', 'minecraft:cracked_stone_bricks',
    'minecraft:stone', 'minecraft:tuff', 'minecraft:polished_andesite',
    'minecraft:oak_planks', 'minecraft:oak_log', 'minecraft:lantern',
    'minecraft:cobblestone',
]
CELLS = [(x,y,z) for x in (2,12) for y in range(1,5) for z in range(3,7)]

def i(n): return struct.pack('>i', n)
def string(s):
    b = s.encode('utf-8')
    return struct.pack('>H', len(b)) + b
def named(kind, name, payload): return bytes([kind]) + string(name) + payload
def sequence(kind, values): return bytes([kind]) + i(len(values)) + b''.join(values)
def comp(*fields): return b''.join(fields) + b'\0'

def blocks():
    """Explicit air interior, intact structural shell and two independent ore faces."""
    sx, sy, sz = SIZE
    cells = set(CELLS)
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                n = 0
                if y == 0:
                    n = 5 if 5 <= x <= 9 else 1
                elif y == sy - 1:
                    n = 1
                elif x in (0,sx-1) or z in (0,sz-1):
                    if not (z in (0,sz-1) and 6 <= x <= 8 and 1 <= y <= 3):
                        n = 2 if (x*17+z*11+y*3)%11 == 0 else 1
                if (x,y,z) in cells:
                    n = 3 if (x+y+z)%3 else 4
                elif x in (1,13) and 2 <= z <= 7 and 1 <= y <= 5:
                    n = 9 if (z+y)%3 else 4
                elif x in (4,10) and z in (2,9) and 1 <= y <= 5:
                    n = 7
                elif y == 5 and z in (2,9) and 4 <= x <= 10:
                    n = 6
                elif y == 1 and x in (5,9) and z in (2,9):
                    n = 8
                yield (x,y,z), n

def structure_bytes():
    palette = [comp(named(8,'Name',string(name))) for name in PALETTE]
    entries = [comp(named(9,'pos',sequence(3,[i(v) for v in pos])),named(3,'state',i(state))) for pos,state in blocks()]
    return named(10,'',comp(named(3,'DataVersion',i(DATA_VERSION)),named(9,'size',sequence(3,[i(v) for v in SIZE])),named(9,'palette',sequence(10,palette)),named(9,'blocks',sequence(10,entries)),named(9,'entities',sequence(10,[]))))

def gzip_bytes():
    # Single stored DEFLATE block: identical bytes on every supported Python.
    raw=structure_bytes()
    if len(raw)>65535:
        raise ValueError("Structure exceeds the reviewed stored-block bound")
    return (bytes.fromhex('1f8b08000000000000ff')+b'\x01'
            +struct.pack('<HH',len(raw),65535-len(raw))+raw
            +struct.pack('<II',zlib.crc32(raw),len(raw)))

if __name__ == '__main__':
    import argparse
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('output',type=Path)
    path=p.parse_args().output
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(gzip_bytes())
