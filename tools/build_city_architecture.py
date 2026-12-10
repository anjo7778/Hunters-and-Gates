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

def residential_shell(b,inside,wall,glass):
    # Retain an authored complete support/approach slab across the native schematic footprint.
    b.fill(0,31,0,0,0,31,'smooth_stone')
    for y in range(16):
        for z in range(32):
            for x in range(32):
                if not inside(x,z):continue
                edge=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
                if y in (0,5,10,15):b.put(x,y,z,'smooth_stone' if y<15 else 'gray_concrete')
                elif edge:b.put(x,y,z,glass if y%5 in (2,3) and (x+z)%5 in (0,1,2) else wall)

def residential_flight(b,x,base):
    b.fill(x-1,x,base+1,base+4,20,25,'air')
    b.fill(x-1,x,base+5,base+5,20,24,'air')
    for step,z in enumerate((24,23,22,21,20),1):
        for xx in (x-1,x):
            b.put(xx,base+step-1,z,'smooth_stone')
            b.put(xx,base+step,z,'polished_andesite_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]')
    b.fill(x-1,x,base+5,base+5,18,19,'smooth_stone')

def home_furniture(b,x,floor,bed_z=13):
    b.bed(x,floor,bed_z);b.put(x+2,floor,bed_z,'barrel[facing=north,open=false]')
    b.put(x+2,floor,bed_z-1,'bookshelf')
    b.put(x,floor,8,'furnace[facing=south,lit=false]');b.put(x+1,floor,8,'water_cauldron[level=3]');b.put(x+2,floor,8,'crafting_table')
    b.put(x,floor,17,'oak_fence');b.put(x,floor+1,17,'oak_pressure_plate[powered=false]')
    b.put(x+1,floor,17,'birch_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]')
    b.put(x+1,floor+3,13,'sea_lantern');b.put(x+1,floor+3,8,'sea_lantern')

def terrace_pair():
    b=Building();inside=lambda x,z:((3<=x<=14 or 17<=x<=28) and 3<=z<=27)
    residential_shell(b,inside,'bricks','light_blue_stained_glass')
    for left,door,stairs in [(3,8,13),(17,22,27)]:
        b.door(door,1,3);b.fill(door-1,door+1,0,0,0,3,'polished_andesite')
        b.fill(left,left+11,4,4,1,2,'green_terracotta')
        for base in (0,5):residential_flight(b,stairs,base)
        for floor in (1,6,11):
            home_furniture(b,left+2,floor)
            # A separate sleeping room, with an ordinary native door from the stair corridor.
            b.fill(left+1,left+8,floor,floor+3,11,11,'white_terracotta')
            b.fill(left+1,left+8,floor,floor+3,16,16,'white_terracotta')
            b.fill(left+8,left+8,floor,floor+3,12,15,'white_terracotta')
            b.door(left+8,floor,14,'east')
        # Third-level terrace is a real setback, retaining the original supported floor.
        b.fill(left,left+11,11,14,3,6,'air');b.fill(left,left+11,11,11,3,3,'glass')
        b.fill(left,left+11,11,14,7,7,'glass');b.door(door,11,7,'north')
        b.door(left+11,1,16,'east')
    return b

def arcade_homes():
    b=Building();inside=lambda x,z:(3<=x<=10 and 4<=z<=27) or (11<=x<=28 and 16<=z<=27)
    residential_shell(b,inside,'smooth_sandstone','cyan_stained_glass')
    b.door(7,1,4);b.fill(6,8,0,0,0,4,'polished_andesite')
    b.door(28,1,18,'east');b.fill(28,31,0,0,17,19,'polished_andesite')
    for base in (0,5):residential_flight(b,26,base)
    # An L-shaped perimeter and open street-facing court, not another rectangular shell.
    b.fill(12,25,0,0,5,15,'smooth_stone')
    # A supported street-facing arcade shelters the shared court without closing it.
    b.fill(12,25,4,4,12,15,'smooth_sandstone')
    for x in (12,18,25):b.fill(x,x,1,3,13,13,'cut_sandstone')
    for x in (13,24):
        b.put(x,1,7,'flower_pot');b.put(x,0,7,'oak_planks')
        b.put(x,1,13,'oak_fence');b.put(x,2,13,'oak_pressure_plate[powered=false]')
    for floor in (1,6,11):
        b.bed(5,floor,14);b.put(8,floor,13,'bookshelf');b.put(8,floor,14,'barrel[facing=north,open=false]')
        for x in (14,20):
            b.bed(x,floor,24);b.put(x+2,floor,24,'barrel[facing=north,open=false]')
            b.put(x+2,floor,23,'bookshelf')
        for x in (14,20):
            b.put(x,floor,17,'furnace[facing=south,lit=false]');b.put(x+1,floor,17,'water_cauldron[level=3]');b.put(x+2,floor,17,'crafting_table')
        for x,z in ((7,8),(14,21),(23,18)):b.put(x,floor+3,z,'sea_lantern')
    return b


def market_lane_homes():
    b=Building()
    b.fill(0,31,0,0,0,31,'smooth_stone')
    def west(x,z,top=False):return 3<=x<=16 and (11 if top else 7)<=z<=27
    def east(x,z):return 21<=x<=28 and 11<=z<=27
    def mass(x,z,y):return (3<=x<=28 and 4<=z<=27) if y<=5 else west(x,z,y>=11) or east(x,z)
    for y in range(1,16):
     for z in range(32):
      for x in range(32):
       slab=(y==5 and 3<=x<=28 and 4<=z<=27) or (y==10 and (west(x,z) or east(x,z) or 16<=x<=21 and 17<=z<=20))
       if slab:b.put(x,y,z,'smooth_stone');continue
       if not mass(x,z,y):continue
       if y==15:b.put(x,y,z,'blackstone');continue
       outer=any(not mass(x+dx,z+dz,y) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
       if outer:
        material='glass' if y%5 in (2,3) and (x+z)%6 in (1,2,3,4) else 'white_concrete'
        if y in (4,9,14):material='black_concrete'
        b.put(x,y,z,material)
    # Independent storefronts and a separate street-accessible apartment lobby.
    for x in [7,15,21,26]:
     b.door(x,1,4);b.fill(x-1,x+1,0,0,0,4,'polished_andesite')
    b.door(28,1,18,'east');b.fill(28,31,0,0,17,19,'polished_andesite')
    for x in [11,19,24]:b.fill(x,x,1,3,5,26,'white_concrete')
    b.fill(4,23,1,3,18,18,'white_concrete')
    for x in [7,15,21]:b.door(x,1,18)
    for x in [11,19,24]:b.door(x,1,22,'east')
    for lo,hi,color in [(4,10,'green_terracotta'),(12,18,'blue_terracotta'),(20,23,'red_terracotta')]:
     b.fill(lo,hi,1,3,4,4,'glass');b.fill(lo,hi,4,4,2,3,color)
    for x in [7,15,21]:b.door(x,1,4)
    # Empty native storage, food-preparation blocks and a public clear aisle.
    for x in [4,10]:
     for z in [8,11,14]:
      b.put(x,1,z,'barrel[facing=east,open=false]');b.put(x,2,z,'bookshelf')
    b.fill(5,9,1,1,16,16,'polished_andesite');b.put(5,1,22,'barrel[facing=north,open=false]')
    for x,z in [(13,9),(17,12)]:
     b.put(x,1,z,'oak_fence');b.put(x,2,z,'oak_pressure_plate[powered=false]')
     for dz,facing in [(-1,'south'),(1,'north')]:
      b.put(x,1,z+dz,'birch_stairs[facing='+facing+',half=bottom,shape=straight,waterlogged=false]')
    for x,state in [(12,'furnace[facing=north,lit=false]'),(13,'water_cauldron[level=3]'),(14,'crafting_table')]:b.put(x,1,16,state)
    b.put(16,1,23,'barrel[facing=north,open=false]');b.put(17,1,23,'bookshelf')
    b.put(21,1,12,'crafting_table');b.put(22,1,12,'barrel[facing=north,open=false]');b.put(22,1,15,'bookshelf')
    # Two tested-style native stair flights, public landing and open-air connecting bridges.
    for base in [0,5]:residential_flight(b,26,base)
    for floor in [6,11]:
     for z in [17,20]:b.fill(17,20,floor,floor, z,z,'iron_bars[north=false,east=true,south=false,west=true,waterlogged=false]')
     b.door(16,floor,18,'east');b.door(21,floor,18,'east')
     b.fill(13,13,floor,floor+3,8 if floor==6 else 12,26,'white_terracotta')
     b.fill(4,12,floor,floor+3,18,18,'white_terracotta')
     for z in [12,22]:b.door(13,floor,z,'east')
     b.fill(25,25,floor,floor+3,12,17,'white_terracotta');b.door(25,floor,16,'east')
     b.fill(22,24,floor,floor+3,17,17,'white_terracotta')
     b.fill(25,25,floor,floor+3,18,19,'air')
     # Four sleeping places per occupied upper level; service owners remain external.
     for x,z in [(6,14),(10,14),(6,23),(23,15)]:
      b.bed(x,floor,z)
      if x!=23:b.put(x,floor,z+2,'barrel[facing=north,open=false]')
     b.put(22,floor,12,'barrel[facing=north,open=false]');b.put(24,floor,12,'bookshelf')
     b.put(22,floor,24,'water_cauldron[level=3]');b.put(23,floor,25,'barrel[facing=north,open=false]')
     for x,z in [(4,16),(4,25),(22,13)]:
      b.put(x,floor,z,'furnace[facing=south,lit=false]');b.put(x+1,floor,z,'water_cauldron[level=3]');b.put(x+2,floor,z,'crafting_table')
     b.door(26,floor,11,'north')
     for x,z in [(7,12),(7,22),(23,17),(26,18)]:b.put(x,floor+3,z,'sea_lantern')
    # Real upper setback, balcony door and rails; no decorative fake elevator or energy source.
    b.fill(3,16,11,14,7,10,'air');b.fill(3,16,15,15,7,10,'air');b.fill(3,16,11,11,7,7,'glass')
    b.fill(3,3,11,11,8,10,'glass');b.fill(16,16,11,11,8,10,'glass');b.door(7,11,11)
    for x,z in [(6,6),(15,6),(21,7),(26,9),(6,24),(16,22)]:b.put(x,4,z,'sea_lantern')
    # Street-level glazing, vertical timber accents and real supported roof-deck planting.
    for x in [3,11,19,24,28]:b.fill(x,x,1,3,4,4,'stripped_dark_oak_log[axis=y]')
    for x in [7,15,21,26]:b.door(x,1,4)
    for x in [4,20,27]:
     b.put(x,6,6,'flower_pot');b.put(x,5,6,'oak_planks')
    for x in range(3,29):b.put(x,6,4,'glass')
    for x,z in [(4,9),(15,9)]:b.put(x,11,z,'flower_pot')
    return b


ARCHITECTURE = (
    ("corner","hg_corner_apartments_01","Corner House and Cafe","north 9-11, north 24-26, east 15-17"),
    ("courtyard","hg_courtyard_apartments_01","Courtyard Apartments","north 9-11, north 24-26, east 15-17"),
    ("terraced","hg_terraced_row_homes_01","Terraced Row Homes","north 7-9, north 21-23, east 15-17"),
    ("arcade","hg_arcade_terrace_homes_01","Arcade Terrace Homes","north 6-8, east 17-19"),
    ("market_lane","hg_market_lane_homes_01","Market Lane Shops and Homes","north 6-8, north 14-16, north 20-22, north 25-27, east 17-19"),
)


def outputs():
    result={};entries=[]
    for kind,name,title,driveway in ARCHITECTURE:
        building = market_lane_homes() if kind == 'market_lane' else terrace_pair() if kind == 'terraced' else arcade_homes() if kind == 'arcade' else build(kind)
        data=building.encoded()
        sidecar=(f'GroundLevelY: 0\nFlipableX: false\nFlipableZ: false\nOddsOfAppearance: 0.35\nDecayable: false\nPristineChance: 1.0\nKeepAir: true\nTitle: {title}\nDriveway: {driveway}\n').encode()
        for family in ('Lowrise','Midrise','Neighborhood'):
            for suffix,value in [('.nbt',data),('.nbt.yml',sidecar)]:
                path=family+'/'+name+suffix
                result[path]=value;entries.append({'path':path,'sha256':hashlib.sha256(value).hexdigest(),'size':len(value)})
    manifest={'schema':1,'policy':'hg_city_architecture_3','provenance':'Original Hunters & Gates architecture; reproducible from tools/build_city_architecture.py. No donor schematic/artwork.','acceptance':'Native generation, access, rendering and save/rejoin must be verified separately. No property/business/NPC owner is granted by this library.','files':entries}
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
