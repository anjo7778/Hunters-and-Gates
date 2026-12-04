"""Reproduce original HG city buildings; no downloaded schematic or artwork."""
from pathlib import Path
import argparse, gzip, hashlib, json, struct
ROOT=Path(__file__).resolve().parents[1]
DEST=ROOT/'addon/src/cityArchitecture/resources/city-architecture'

def text(s):
    v=s.encode('utf-8');return struct.pack('>H',len(v))+v

def field(t,n,v):return bytes([t])+text(n)+v

def number(n):return struct.pack('>i',n)

def compound(items):return b''.join(items)+b'\0'

def integers(xs):return bytes([3])+number(len(xs))+b''.join(number(x) for x in xs)

def state_tag(s):
    name,_,tail=s.partition('[')
    fields=[field(8,'Name',text('minecraft:'+name))]
    if tail:
        properties=dict(x.split('=',1) for x in tail[:-1].split(','))
        fields.append(field(10,'Properties',compound(field(8,k,text(v)) for k,v in sorted(properties.items()))))
    return compound(fields)

class Building:
    size=(32,18,32)
    def __init__(self):self.blocks={}
    def put(self,x,y,z,s):
        assert 0<=x<32 and 0<=y<18 and 0<=z<32
        self.blocks[x,y,z]=s
    def fill(self,x1,x2,y1,y2,z1,z2,s):
        for y in range(y1,y2+1):
            for z in range(z1,z2+1):
                for x in range(x1,x2+1):self.put(x,y,z,s)
    def door(self,x,y,z,facing='north'):
        for part,dy in [('lower',0),('upper',1)]:
            self.put(x,y+dy,z,f'birch_door[facing={facing},half={part},hinge=left,open=false,powered=false]')
    def bed(self,x,y,z):
        self.put(x,y,z,'light_blue_bed[facing=north,part=foot,occupied=false]')
        self.put(x,y,z-1,'light_blue_bed[facing=north,part=head,occupied=false]')
    def encoded(self):
        # Explicit source air is intentional: CityWorld's own KeepAir/shapeFoundation
        # clears a new schematic footprint during native generation, never a test paste.
        states=sorted(set(self.blocks.values())|{'air'})
        ids={s:i for i,s in enumerate(states)};blocks=[]
        for y in range(18):
            for z in range(32):
                for x in range(32):
                    blocks.append(compound([field(9,'pos',integers([x,y,z])),field(3,'state',number(ids[self.blocks.get((x,y,z),'air')]))]))
        tag=compound([field(3,'DataVersion',number(3955)),field(9,'size',integers(list(self.size))),
            field(9,'palette',bytes([10])+number(len(states))+b''.join(state_tag(s) for s in states)),
            field(9,'blocks',bytes([10])+number(len(blocks))+b''.join(blocks)),field(9,'entities',bytes([10])+number(0))])
        data=bytearray(gzip.compress(field(10,'',tag),mtime=0))
        data[9]=255  # Normalize zlib's platform OS byte for reproducible Windows/Linux output.
        return bytes(data)

def build(kind):
    b=Building();courtyard=kind=='courtyard'
    wall='smooth_quartz' if not courtyard else 'bricks'
    b.fill(0,31,0,0,0,31,'smooth_stone')
    def inside(x,z):return 3<=x<=28 and 4<=z<=27 and not(courtyard and 10<=x<=21 and z>=11)
    for y in range(1,16):
        for z in range(4,28):
            for x in range(3,29):
                if not inside(x,z):continue
                outer=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
                if y in (5,10,15):b.put(x,y,z,'smooth_stone' if y<15 else 'gray_concrete')
                elif outer:
                    window=y%5 in (2,3) and (x%5 in (0,1,2) if z in (4,27) else z%5 in (0,1,2))
                    b.put(x,y,z,'light_blue_stained_glass' if window else wall)
    # Recessed transparent street front and separate apartment stair entrance.
    b.fill(5,21,1,3,4,4,'glass')
    b.door(10,1,4);b.door(25,1,4)
    b.fill(4,27,4,4,2,3,'gray_concrete' if not courtyard else 'green_terracotta')
    # Walkable approach is part of the authored building, not a decorative gap.
    for x in (10,25):b.fill(x-1,x+1,0,0,0,4,'polished_andesite')
    # A rear/side exit allows street access after any native schematic rotation.
    b.door(28,1,16,'east');b.fill(28,31,0,0,15,17,'polished_andesite')
    if courtyard:
        b.fill(11,20,0,0,13,25,'grass_block')
        b.fill(14,17,0,0,11,31,'smooth_stone')
        b.door(15,1,10,'south')
        for x in (11,20):
            for z in (14,24):b.put(x,1,z,'flower_pot');b.put(x,0,z,'oak_planks')
    # Ground-floor cafe: real native furnace, water basin, barrels, tables and seats.
    b.fill(5,18,1,1,8,8,'polished_andesite')
    for x in (6,9,12,15):b.put(x,1,7,'barrel[facing=north,open=false]')
    b.put(17,1,7,'furnace[facing=north,lit=false]');b.put(18,1,7,'water_cauldron[level=3]')
    for x,z in ((7,12),(16,12),(7,20)):
        if courtyard and x>=10 and z>=11:continue
        b.put(x,1,z,'oak_fence');b.put(x,2,z,'oak_pressure_plate[powered=false]')
        b.put(x,1,z+1,'birch_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]')
        b.put(x,1,z-1,'birch_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]')
    # One original five-block-rise staircase per storey. Landings connect to the
    # native floor; the upper opening preserves two blocks of headroom.
    for base in (0,5):
        b.fill(24,26,base+1,base+4,20,25,'air')
        b.fill(24,26,base+5,base+5,20,24,'air')
        for step,z in enumerate((24,23,22,21,20),1):
            for x in (25,26):
                b.put(x,base+step-1,z,'smooth_stone')
                b.put(x,base+step,z,'polished_andesite_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]')
        b.fill(25,26,base+5,base+5,18,19,'smooth_stone')
    # Actual upstairs homes: bedrooms, kitchens, storage and a connected corridor.
    for floor in (6,11):
        for x,z in ((6,9 if courtyard else 13),(6,19),(22,9)):
            b.bed(x,floor,z)
            b.put(x+2,floor,z,'barrel[facing=north,open=false]')
            b.put(x+2,floor,z-1,'bookshelf')
        b.put(23,floor,12,'furnace[facing=west,lit=false]')
        b.put(23,floor,13,'water_cauldron[level=3]')
        b.put(23,floor,14,'crafting_table')
        if not courtyard:
            # Offset balcony/terrace cuts the upper front corner, breaking a boxy mass.
            b.fill(3,11,floor,floor+3,4,8,'air')
            b.fill(3,11,floor-1,floor-1,4,8,'smooth_stone')
            b.fill(3,11,floor,floor,4,4,'glass_pane[north=false,east=true,south=false,west=true,waterlogged=false]')
            b.fill(3,3,floor,floor,5,8,'glass_pane[north=true,east=false,south=true,west=false,waterlogged=false]')
            b.fill(4,10,floor,floor+3,9,9,'glass')
            b.door(10,floor,9,'north')
    # Distributed ceiling lighting is authored, not inserted by the camera fixture.
    for y in (4,9,14):
        for x,z in ((8,6),(19,6),(7,22),(24,17)):
            if inside(x,z):b.put(x,y,z,'sea_lantern')
    return b

def outputs():
    result={};entries=[]
    for kind,name,title in [('corner','hg_corner_apartments_01','Corner House and Cafe'),('courtyard','hg_courtyard_apartments_01','Courtyard Apartments')]:
        data=build(kind).encoded()
        sidecar=(f'GroundLevelY: 0\nFlipableX: false\nFlipableZ: false\nOddsOfAppearance: 0.35\nDecayable: false\nPristineChance: 1.0\nKeepAir: true\nTitle: {title}\nDriveway: north 9-11, north 24-26, east 15-17\n').encode()
        for family in ('Lowrise','Midrise','Neighborhood'):
            for suffix,value in [('.nbt',data),('.nbt.yml',sidecar)]:
                path=family+'/'+name+suffix
                result[path]=value;entries.append({'path':path,'sha256':hashlib.sha256(value).hexdigest(),'size':len(value)})
    manifest={'schema':1,'policy':'hg_city_architecture_1','provenance':'Original Hunters & Gates architecture; reproducible from tools/build_city_architecture.py. No donor schematic/artwork.','acceptance':'Native generation, access, rendering and save/rejoin must be verified separately. No property/business/NPC owner is granted by this library.','files':entries}
    result['manifest.json']=(json.dumps(manifest,indent=2)+'\n').encode()
    return result

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--check',action='store_true');args=parser.parse_args()
    for name,data in outputs().items():
        target=DEST/name
        if args.check:
            if not target.is_file() or target.read_bytes()!=data:raise SystemExit('Changed original architecture: '+name)
        else:target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
    print('Original architecture '+('verified' if args.check else 'built')+'; native acceptance remains separate')
if __name__=='__main__':main()
