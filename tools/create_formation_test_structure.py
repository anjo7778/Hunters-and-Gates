"""Reproduce the original, asset-free GameTest arena for shared formations."""
from pathlib import Path
import gzip
import struct

def string(value):
    raw=value.encode('utf-8')
    return struct.pack('>H',len(raw))+raw

def named(kind,name,value):return bytes([kind])+string(name)+value
def integer(value):return struct.pack('>i',value)
def ints(values):return bytes([3])+integer(len(values))+b''.join(map(integer,values))
def compound(fields):return b''.join(fields)+b'\0'
def strings(name):return compound([named(8,'Name',string(name))])

def build():
    blocks=[]
    for x in range(32):
        for y in range(16):
            for z in range(32):
                blocks.append(compound([named(9,'pos',ints([x,y,z])),named(3,'state',integer(0 if y==0 else 1))]))
    value=compound([named(3,'DataVersion',integer(3955)),named(9,'size',ints([32,16,32])),
                    named(9,'palette',bytes([10])+integer(2)+strings('minecraft:stone')+strings('minecraft:air')),
                    named(9,'blocks',bytes([10])+integer(len(blocks))+b''.join(blocks)),named(9,'entities',bytes([10])+integer(0))])
    target=Path(__file__).resolve().parents[1]/'addon/src/gameTest/resources/data/huntersgates/structure/formation_arena.nbt'
    target.write_bytes(gzip.compress(named(10,'',value),mtime=0))
    print('Formation arena:',target.stat().st_size,'bytes; original test geometry only')

if __name__=='__main__':build()
